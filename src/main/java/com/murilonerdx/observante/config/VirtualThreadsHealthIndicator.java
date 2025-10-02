package com.murilonerdx.observante.config;

import com.murilonerdx.observante.service.ConcurrencyDemoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Health Indicator específico para Virtual Threads
 *
 * Monitora:
 * - Estado geral das operações
 * - Taxa de erro
 * - Uso de memória
 * - Performance das Virtual Threads
 */
@Component("virtualThreads")
public class VirtualThreadsHealthIndicator implements HealthIndicator {

	@Autowired
	private ConcurrencyDemoService concurrencyService;

	private static final double ERROR_RATE_THRESHOLD = 0.1; // 10%
	private static final double MEMORY_USAGE_THRESHOLD = 0.9; // 90%

	@Override
	public Health health() {
		try {
			// Coleta métricas básicas
			long operationCount = concurrencyService.getOperationCount();
			long errorCount = concurrencyService.getErrorCount();
			long timeoutCount = concurrencyService.getTimeoutCount();
			int activeThreads = Thread.activeCount();

			// Calcula taxa de erro
			double errorRate = operationCount > 0 ?
					(double) errorCount / operationCount : 0.0;

			// Calcula taxa de timeout
			double timeoutRate = operationCount > 0 ?
					(double) timeoutCount / operationCount : 0.0;

			// Informações de memória
			Runtime runtime = Runtime.getRuntime();
			long usedMemory = runtime.totalMemory() - runtime.freeMemory();
			double memoryUsage = (double) usedMemory / runtime.maxMemory();

			Health.Builder healthBuilder = Health.up()
					.withDetail("operationCount", operationCount)
					.withDetail("errorCount", errorCount)
					.withDetail("timeoutCount", timeoutCount)
					.withDetail("errorRate", String.format("%.2f%%", errorRate * 100))
					.withDetail("timeoutRate", String.format("%.2f%%", timeoutRate * 100))
					.withDetail("activeThreads", activeThreads)
					.withDetail("memoryUsagePercent", String.format("%.2f%%", memoryUsage * 100))
					.withDetail("virtualThreadsSupported", true)
					.withDetail("javaVersion", System.getProperty("java.version"))
					.withDetail("lockStates", getLockStates());

			// Determina status de saúde
			if (errorRate > ERROR_RATE_THRESHOLD) {
				return healthBuilder
						.down()
						.withDetail("reason", String.format("High error rate: %.2f%% (threshold: %.2f%%)",
								errorRate * 100, ERROR_RATE_THRESHOLD * 100))
						.build();
			}

			if (memoryUsage > MEMORY_USAGE_THRESHOLD) {
				return healthBuilder
						.down()
						.withDetail("reason", String.format("High memory usage: %.2f%% (threshold: %.2f%%)",
								memoryUsage * 100, MEMORY_USAGE_THRESHOLD * 100))
						.build();
			}

			if (timeoutRate > 0.05) { // 5% de timeouts
				return healthBuilder
						.down()
						.withDetail("reason", String.format("High timeout rate: %.2f%%", timeoutRate * 100))
						.build();
			}

			return healthBuilder
					.withDetail("status", "All systems operational")
					.build();

		} catch (Exception e) {
			return Health.down()
					.withDetail("error", e.getMessage())
					.withDetail("exception", e.getClass().getSimpleName())
					.build();
		}
	}

	private Map<String, Object> getLockStates() {
		Map<String, Object> lockStates = new HashMap<>();
		lockStates.put("reentrantLockHeld", concurrencyService.isReentrantLockHeld());
		lockStates.put("readLockCount", concurrencyService.getReadLockCount());
		lockStates.put("writeLocked", concurrencyService.isWriteLocked());
		lockStates.put("semaphoreAvailable", concurrencyService.getSemaphoreAvailablePermits());
		lockStates.put("semaphoreQueue", concurrencyService.getSemaphoreQueueLength());
		return lockStates;
	}
}
