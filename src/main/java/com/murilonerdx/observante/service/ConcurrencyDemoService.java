package com.murilonerdx.observante.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.observation.annotation.Observed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.concurrent.locks.StampedLock;

/**
 * Service que demonstra diferentes mecanismos de concorrência e sincronização
 */
@Service
public class ConcurrencyDemoService {

    private static final Logger logger = LoggerFactory.getLogger(ConcurrencyDemoService.class);

    // Diferentes tipos de locks para demonstração
    private final ReentrantLock reentrantLock = new ReentrantLock(true);
    private final ReentrantReadWriteLock readWriteLock = new ReentrantReadWriteLock(true);
    private final StampedLock stampedLock = new StampedLock();
    private final Semaphore semaphore = new Semaphore(3, true);

    private final MeterRegistry meterRegistry;
    private final Counter virtualThreadCounter;

    // Pre-registered Timers to avoid allocation overhead on every request
    private final Timer reentrantTimer;
    private final Timer reentrantTimeoutTimer;
    private final Timer reentrantInterruptedTimer;
    private final Timer readTimer;
    private final Timer writeTimer;
    private final Timer optimisticTimer;
    private final Timer pessimisticTimer;
    private final Timer semaphoreTimer;
    private final Timer semaphoreInterruptedTimer;

    // Contadores para estatísticas
    private final AtomicLong operationCounter = new AtomicLong(0);
    private final AtomicLong errorCounter = new AtomicLong(0);
    private final AtomicLong timeoutCounter = new AtomicLong(0);

    // Dados compartilhados - Separados por estratégia de Lock para evitar Race Conditions
    private volatile String sharedDataRW = "Initial RW Value - " + System.currentTimeMillis();
    private volatile String sharedDataReentrant = "Initial Reentrant Value - " + System.currentTimeMillis();
    
    private volatile long readOnlyData = System.currentTimeMillis();

    public ConcurrencyDemoService(MeterRegistry meterRegistry, Counter virtualThreadCounter) {
        this.meterRegistry = meterRegistry;
        this.virtualThreadCounter = virtualThreadCounter;

        // Initialize Metrics once
        this.reentrantTimer = Timer.builder("reentrant.lock.acquisition.time")
                .description("Time to acquire ReentrantLock")
                .tag("lock.type", "reentrant")
                .register(meterRegistry);
        
        this.reentrantTimeoutTimer = Timer.builder("reentrant.lock.timeout")
                .tag("result", "timeout")
                .register(meterRegistry);
        
        this.reentrantInterruptedTimer = Timer.builder("reentrant.lock.interrupted")
                .tag("result", "interrupted")
                .register(meterRegistry);

        this.readTimer = Timer.builder("readwrite.lock.read.time")
                .tag("operation", "read")
                .register(meterRegistry);

        this.writeTimer = Timer.builder("readwrite.lock.write.time")
                .tag("operation", "write")
                .register(meterRegistry);

        this.optimisticTimer = Timer.builder("stamped.lock.optimistic.time")
                .tag("read.type", "optimistic")
                .register(meterRegistry);

        this.pessimisticTimer = Timer.builder("stamped.lock.pessimistic.time")
                .tag("read.type", "pessimistic")
                .register(meterRegistry);

        this.semaphoreTimer = Timer.builder("semaphore.acquisition.time")
                .tag("resource", "limited")
                .register(meterRegistry);

        this.semaphoreInterruptedTimer = Timer.builder("semaphore.interrupted")
                .tag("result", "interrupted")
                .register(meterRegistry);
    }

    /**
     * Demonstração de ReentrantLock
     */
    @Observed(name = "reentrant.lock.operation", contextualName = "reentrant-lock-demo")
    public String demonstrateReentrantLock(String newValue) {
        String threadName = Thread.currentThread().getName();
        boolean isVirtual = Thread.currentThread().isVirtual();

        logger.info("🔒 Thread {} ({}) tentando adquirir ReentrantLock",
                threadName, isVirtual ? "Virtual" : "Platform");

        Timer.Sample sample = Timer.start(meterRegistry);

        try {
            if (reentrantLock.tryLock(3, TimeUnit.SECONDS)) {
                try {
                    sample.stop(reentrantTimer);

                    logger.info("✅ Thread {} adquiriu ReentrantLock", threadName);

                    performSimulatedWork(1500, "ReentrantLock operation");

                    String oldValue = sharedDataReentrant;
                    sharedDataReentrant = String.format("%s - processed by %s at %d",
                            newValue, threadName, System.currentTimeMillis());

                    operationCounter.incrementAndGet();
                    if (isVirtual) {
                        virtualThreadCounter.increment();
                    }

                    return String.format("Old: '%s' | New by: %s (%s thread)",
                            oldValue, threadName, isVirtual ? "Virtual" : "Platform");

                } finally {
                    reentrantLock.unlock();
                    logger.info("🔓 Thread {} liberou ReentrantLock", threadName);
                }
            } else {
                sample.stop(reentrantTimeoutTimer);
                timeoutCounter.incrementAndGet();
                return "Lock acquisition timeout after 3 seconds";
            }
        } catch (InterruptedException e) {
            sample.stop(reentrantInterruptedTimer);
            Thread.currentThread().interrupt();
            errorCounter.incrementAndGet();
            return "Operation was interrupted";
        }
    }

    /**
     * ReadWriteLock - Leitura
     */
    @Observed(name = "read.write.lock.read", contextualName = "read-write-lock-read")
    public String readWithReadWriteLock() {
        String threadName = Thread.currentThread().getName();
        boolean isVirtual = Thread.currentThread().isVirtual();

        logger.info("📖 Thread {} ({}) iniciando leitura", threadName, isVirtual ? "Virtual" : "Platform");

        Timer.Sample sample = Timer.start(meterRegistry);
        readWriteLock.readLock().lock();

        try {
            sample.stop(readTimer);

            performSimulatedWork(800, "Read operation");

            operationCounter.incrementAndGet();
            return String.format("Data: '%s' | Read by: %s (%s)",
                    sharedDataRW, threadName, isVirtual ? "Virtual" : "Platform");

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            errorCounter.incrementAndGet();
            return "Read operation was interrupted";
        } finally {
            readWriteLock.readLock().unlock();
        }
    }

    /**
     * ReadWriteLock - Escrita
     */
    @Observed(name = "read.write.lock.write", contextualName = "read-write-lock-write")
    public void writeWithReadWriteLock(String newValue) {
        String threadName = Thread.currentThread().getName();
        boolean isVirtual = Thread.currentThread().isVirtual();

        Timer.Sample sample = Timer.start(meterRegistry);
        readWriteLock.writeLock().lock();

        try {
            sample.stop(writeTimer);

            performSimulatedWork(1200, "Write operation");

            sharedDataRW = String.format("%s - written by %s (%s)",
                    newValue, threadName, isVirtual ? "Virtual" : "Platform");
            readOnlyData = System.currentTimeMillis();

            operationCounter.incrementAndGet();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            errorCounter.incrementAndGet();
        } finally {
            readWriteLock.writeLock().unlock();
        }
    }

    /**
     * StampedLock
     */
    @Observed(name = "stamped.lock.optimistic", contextualName = "stamped-lock-optimistic")
    public String optimisticRead() {
        String threadName = Thread.currentThread().getName();
        boolean isVirtual = Thread.currentThread().isVirtual();

        Timer.Sample sample = Timer.start(meterRegistry);

        // Optimistic read
        long stamp = stampedLock.tryOptimisticRead();
        String data = sharedDataRW; // Use RW data for this demo too, safely
        long timestamp = readOnlyData;

        if (!stampedLock.validate(stamp)) {
            // Fallback para pessimistic read
            stamp = stampedLock.readLock();
            try {
                data = sharedDataRW;
                timestamp = readOnlyData;
                sample.stop(pessimisticTimer);
            } finally {
                stampedLock.unlockRead(stamp);
            }
        } else {
            sample.stop(optimisticTimer);
        }

        operationCounter.incrementAndGet();

        return String.format("OptimisticRead - Data: '%s' | Thread: %s (%s)",
                data, threadName, isVirtual ? "Virtual" : "Platform");
    }

    /**
     * Semaphore
     */
    @Observed(name = "semaphore.operation", contextualName = "semaphore-demo")
    public String demonstrateSemaphore() {
        String threadName = Thread.currentThread().getName();
        boolean isVirtual = Thread.currentThread().isVirtual();

        Timer.Sample sample = Timer.start(meterRegistry);

        try {
            semaphore.acquire();
            sample.stop(semaphoreTimer);

            performSimulatedWork(2000, "Semaphore resource usage");

            operationCounter.incrementAndGet();

            return String.format("Semaphore used by %s (%s thread)",
                    threadName, isVirtual ? "Virtual" : "Platform");

        } catch (InterruptedException e) {
            sample.stop(semaphoreInterruptedTimer);

            Thread.currentThread().interrupt();
            errorCounter.incrementAndGet();
            return "Semaphore acquisition was interrupted";
        } finally {
            semaphore.release();
        }
    }

    /**
     * Synchronized com pinning - MANTIDO PARA DEMONSTRAÇÃO
     */
    @Deprecated
    @Observed(name = "synchronized.pinning.demo", contextualName = "synchronized-pinning-problem")
    public synchronized String demonstrateSynchronizedPinning() {
        String threadName = Thread.currentThread().getName();
        boolean isVirtual = Thread.currentThread().isVirtual();

        if (isVirtual) {
            logger.warn("⚠️ ATENÇÃO: synchronized pode causar PINNING em Virtual Thread!");
        }

        try {
            Thread.sleep(1000);
            operationCounter.incrementAndGet();
            return String.format("SYNCHRONIZED by %s (%s) - PINNING may occur!",
                    threadName, isVirtual ? "Virtual" : "Platform");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            errorCounter.incrementAndGet();
            return "Synchronized operation interrupted";
        }
    }

    /**
     * Simula trabalho
     */
    private void performSimulatedWork(long durationMs, String operation) throws InterruptedException {
        long endTime = System.currentTimeMillis() + durationMs;
        while (System.currentTimeMillis() < endTime) {
            if (Thread.interrupted()) {
                throw new InterruptedException("Work interrupted: " + operation);
            }
            Thread.sleep(100);
        }
    }

    // Getters para métricas
    public long getOperationCount() { return operationCounter.get(); }
    public long getErrorCount() { return errorCounter.get(); }
    public long getTimeoutCount() { return timeoutCounter.get(); }
    
    // Returns the primary shared data (managed by RW Lock)
    public String getCurrentSharedData() { return sharedDataRW; }
    public String getReentrantData() { return sharedDataReentrant; }
    
    public long getCurrentReadOnlyData() { return readOnlyData; }
    public int getSemaphoreAvailablePermits() { return semaphore.availablePermits(); }
    public int getSemaphoreQueueLength() { return semaphore.getQueueLength(); }
    public boolean isReentrantLockHeld() { return reentrantLock.isLocked(); }
    public int getReadLockCount() { return readWriteLock.getReadLockCount(); }
    public boolean isWriteLocked() { return readWriteLock.isWriteLocked(); }
}
