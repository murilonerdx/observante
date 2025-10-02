package com.murilonerdx.observante.controller;

import com.murilonerdx.observante.service.ConcurrencyDemoService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/concurrency")
public class ConcurrencyDemoController {

	private final ConcurrencyDemoService demoService;

	public ConcurrencyDemoController(ConcurrencyDemoService demoService) {
		this.demoService = demoService;
	}

	/**
	 * ReentrantLock
	 */
	@PostMapping("/reentrant")
	public String reentrantLock(@RequestParam(defaultValue = "NewValue") String value) {
		return demoService.demonstrateReentrantLock(value);
	}

	/**
	 * ReadWriteLock - leitura
	 */
	@GetMapping("/read")
	public String readWithRWLock() {
		return demoService.readWithReadWriteLock();
	}

	/**
	 * ReadWriteLock - escrita
	 */
	@PostMapping("/write")
	public String writeWithRWLock(@RequestParam(defaultValue = "WriteValue") String value) {
		demoService.writeWithReadWriteLock(value);
		return "Write operation completed!";
	}

	/**
	 * StampedLock (optimistic read)
	 */
	@GetMapping("/stamped")
	public String stampedOptimisticRead() {
		return demoService.optimisticRead();
	}

	/**
	 * Semaphore
	 */
	@GetMapping("/semaphore")
	public String semaphoreDemo() {
		return demoService.demonstrateSemaphore();
	}

	/**
	 * Synchronized (demonstra pinning em Virtual Threads)
	 */
	@GetMapping("/synchronized")
	public String synchronizedDemo() {
		return demoService.demonstrateSynchronizedPinning();
	}

	/**
	 * Estado atual das métricas internas
	 */
	@GetMapping("/metrics")
	public Object metricsSnapshot() {
		return new Object() {
			public final long operations = demoService.getOperationCount();
			public final long errors = demoService.getErrorCount();
			public final long timeouts = demoService.getTimeoutCount();
			public final String sharedData = demoService.getCurrentSharedData();
			public final long readOnlyData = demoService.getCurrentReadOnlyData();
			public final int semaphorePermits = demoService.getSemaphoreAvailablePermits();
			public final int semaphoreQueue = demoService.getSemaphoreQueueLength();
			public final boolean reentrantLocked = demoService.isReentrantLockHeld();
			public final int readLockCount = demoService.getReadLockCount();
			public final boolean writeLocked = demoService.isWriteLocked();
		};
	}
}

