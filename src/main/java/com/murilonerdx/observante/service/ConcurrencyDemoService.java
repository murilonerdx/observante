package com.murilonerdx.observante.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.concurrent.locks.StampedLock;
import java.util.concurrent.Semaphore;

/**
 * Service que demonstra diferentes mecanismos de concorrência e sincronização
 *
 * CORREÇÃO APLICADA: Removido uso de Timer.tag() que não existe
 * Substituído por Timer.builder().tag().register() que é a forma correta
 */
@Service
public class ConcurrencyDemoService {

    private static final Logger logger = LoggerFactory.getLogger(ConcurrencyDemoService.class);

    // Diferentes tipos de locks para demonstração
    private final ReentrantLock reentrantLock = new ReentrantLock(true);
    private final ReentrantReadWriteLock readWriteLock = new ReentrantReadWriteLock(true);
    private final StampedLock stampedLock = new StampedLock();
    private final Semaphore semaphore = new Semaphore(3, true);

    // Métricas injetadas
    @Autowired
    private Counter virtualThreadCounter;

    @Autowired
    private Timer lockAcquisitionTimer;

    @Autowired
    private MeterRegistry meterRegistry;

    // Contadores para estatísticas
    private final AtomicLong operationCounter = new AtomicLong(0);
    private final AtomicLong errorCounter = new AtomicLong(0);
    private final AtomicLong timeoutCounter = new AtomicLong(0);

    // Dados compartilhados
    private volatile String sharedData = "Initial Value - " + System.currentTimeMillis();
    private volatile long readOnlyData = System.currentTimeMillis();

    /**
     * Demonstração de ReentrantLock - CORRIGIDO
     */
    @Observed(name = "reentrant.lock.operation", contextualName = "reentrant-lock-demo")
    public String demonstrateReentrantLock(String newValue) {
        String threadName = Thread.currentThread().getName();
        boolean isVirtual = Thread.currentThread().isVirtual();

        logger.info("🔒 Thread {} ({}) tentando adquirir ReentrantLock",
                threadName, isVirtual ? "Virtual" : "Platform");

        // CORREÇÃO: Criar timer específico com tags
        Timer reentrantTimer = Timer.builder("reentrant.lock.acquisition.time")
                .description("Time to acquire ReentrantLock")
                .tag("lock.type", "reentrant")
                .register(meterRegistry);

        Timer.Sample sample = Timer.start(meterRegistry);

        try {
            if (reentrantLock.tryLock(3, TimeUnit.SECONDS)) {
                try {
                    sample.stop(reentrantTimer);

                    logger.info("✅ Thread {} adquiriu ReentrantLock", threadName);

                    performSimulatedWork(1500, "ReentrantLock operation");

                    String oldValue = sharedData;
                    sharedData = String.format("%s - processed by %s at %d",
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
                Timer timeoutTimer = Timer.builder("reentrant.lock.timeout")
                        .tag("result", "timeout")
                        .register(meterRegistry);
                sample.stop(timeoutTimer);

                timeoutCounter.incrementAndGet();
                return "Lock acquisition timeout after 3 seconds";
            }
        } catch (InterruptedException e) {
            Timer interruptedTimer = Timer.builder("reentrant.lock.interrupted")
                    .tag("result", "interrupted")
                    .register(meterRegistry);
            sample.stop(interruptedTimer);

            Thread.currentThread().interrupt();
            errorCounter.incrementAndGet();
            return "Operation was interrupted";
        }
    }

    /**
     * ReadWriteLock - Leitura - CORRIGIDO
     */
    @Observed(name = "read.write.lock.read", contextualName = "read-write-lock-read")
    public String readWithReadWriteLock() {
        String threadName = Thread.currentThread().getName();
        boolean isVirtual = Thread.currentThread().isVirtual();

        logger.info("📖 Thread {} ({}) iniciando leitura", threadName, isVirtual ? "Virtual" : "Platform");

        Timer readTimer = Timer.builder("readwrite.lock.read.time")
                .tag("operation", "read")
                .register(meterRegistry);

        Timer.Sample sample = Timer.start(meterRegistry);
        readWriteLock.readLock().lock();

        try {
            sample.stop(readTimer);

            performSimulatedWork(800, "Read operation");

            operationCounter.incrementAndGet();
            return String.format("Data: '%s' | Read by: %s (%s)",
                    sharedData, threadName, isVirtual ? "Virtual" : "Platform");

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            errorCounter.incrementAndGet();
            return "Read operation was interrupted";
        } finally {
            readWriteLock.readLock().unlock();
        }
    }

    /**
     * ReadWriteLock - Escrita - CORRIGIDO
     */
    @Observed(name = "read.write.lock.write", contextualName = "read-write-lock-write")
    public void writeWithReadWriteLock(String newValue) {
        String threadName = Thread.currentThread().getName();
        boolean isVirtual = Thread.currentThread().isVirtual();

        Timer writeTimer = Timer.builder("readwrite.lock.write.time")
                .tag("operation", "write")
                .register(meterRegistry);

        Timer.Sample sample = Timer.start(meterRegistry);
        readWriteLock.writeLock().lock();

        try {
            sample.stop(writeTimer);

            performSimulatedWork(1200, "Write operation");

            sharedData = String.format("%s - written by %s (%s)",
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
     * StampedLock - CORRIGIDO
     */
    @Observed(name = "stamped.lock.optimistic", contextualName = "stamped-lock-optimistic")
    public String optimisticRead() {
        String threadName = Thread.currentThread().getName();
        boolean isVirtual = Thread.currentThread().isVirtual();

        Timer optimisticTimer = Timer.builder("stamped.lock.optimistic.time")
                .tag("read.type", "optimistic")
                .register(meterRegistry);

        Timer.Sample sample = Timer.start(meterRegistry);

        // Optimistic read
        long stamp = stampedLock.tryOptimisticRead();
        String data = sharedData;
        long timestamp = readOnlyData;

        if (!stampedLock.validate(stamp)) {
            // Fallback para pessimistic read
            Timer pessimisticTimer = Timer.builder("stamped.lock.pessimistic.time")
                    .tag("read.type", "pessimistic")
                    .register(meterRegistry);

            stamp = stampedLock.readLock();
            try {
                data = sharedData;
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
     * Semaphore - CORRIGIDO
     */
    @Observed(name = "semaphore.operation", contextualName = "semaphore-demo")
    public String demonstrateSemaphore() {
        String threadName = Thread.currentThread().getName();
        boolean isVirtual = Thread.currentThread().isVirtual();

        Timer semaphoreTimer = Timer.builder("semaphore.acquisition.time")
                .tag("resource", "limited")
                .register(meterRegistry);

        Timer.Sample sample = Timer.start(meterRegistry);

        try {
            semaphore.acquire();
            sample.stop(semaphoreTimer);

            performSimulatedWork(2000, "Semaphore resource usage");

            operationCounter.incrementAndGet();

            return String.format("Semaphore used by %s (%s thread)",
                    threadName, isVirtual ? "Virtual" : "Platform");

        } catch (InterruptedException e) {
            Timer interruptedTimer = Timer.builder("semaphore.interrupted")
                    .tag("result", "interrupted")
                    .register(meterRegistry);
            sample.stop(interruptedTimer);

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
    public String getCurrentSharedData() { return sharedData; }
    public long getCurrentReadOnlyData() { return readOnlyData; }
    public int getSemaphoreAvailablePermits() { return semaphore.availablePermits(); }
    public int getSemaphoreQueueLength() { return semaphore.getQueueLength(); }
    public boolean isReentrantLockHeld() { return reentrantLock.isLocked(); }
    public int getReadLockCount() { return readWriteLock.getReadLockCount(); }
    public boolean isWriteLocked() { return readWriteLock.isWriteLocked(); }
}