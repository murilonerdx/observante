package com.murilonerdx.observante.config;

import com.murilonerdx.observante.service.ConcurrencyDemoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;

/**
 * Health Indicator para performance geral
 */
@Component("performance")
public class PerformanceHealthIndicator implements HealthIndicator {

	@Autowired
	private ConcurrencyDemoService concurrencyService;

	@Override
	public Health health() {
		try {
			long startTime = System.nanoTime();

			// Testa operação simples para medir latência
			String testResult = concurrencyService.getCurrentSharedData();

			long endTime = System.nanoTime();
			long latencyMicros = (endTime - startTime) / 1000;

			// Informações de GC
			long gcCount = getGCCount();
			long gcTime = getGCTime();

			Health.Builder healthBuilder = Health.up()
					.withDetail("operationLatencyMicros", latencyMicros)
					.withDetail("gcCount", gcCount)
					.withDetail("gcTimeMs", gcTime)
					.withDetail("testOperation", "SUCCESS")
					.withDetail("systemLoadAverage", getSystemLoadAverage());

			// Alerta se latência muito alta
			if (latencyMicros > 10000) { // 10ms
				healthBuilder
						.status("WARNING")
						.withDetail("warning", "High operation latency detected");
			}

			// Alerta se muito tempo em GC
			if (gcTime > 1000 && gcCount > 0) {
				double avgGcTime = (double) gcTime / gcCount;
				if (avgGcTime > 100) { // 100ms médio de GC
					healthBuilder
							.status("WARNING")
							.withDetail("warning", "High GC time detected");
				}
			}

			return healthBuilder.build();

		} catch (Exception e) {
			return Health.down()
					.withDetail("error", e.getMessage())
					.withDetail("testOperation", "FAILED")
					.build();
		}
	}

	private long getGCCount() {
		return ManagementFactory.getGarbageCollectorMXBeans()
				.stream()
				.mapToLong(GarbageCollectorMXBean::getCollectionCount)
				.sum();
	}

	private long getGCTime() {
		return ManagementFactory.getGarbageCollectorMXBeans()
				.stream()
				.mapToLong(GarbageCollectorMXBean::getCollectionTime)
				.sum();
	}

	private double getSystemLoadAverage() {
		return ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage();
	}
}
