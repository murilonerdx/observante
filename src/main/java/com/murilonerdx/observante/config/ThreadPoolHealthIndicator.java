package com.murilonerdx.observante.config;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.Map;

/**
 * Health Indicator para Thread Pool e sistema
 * 
 * Monitora:
 * - Threads do sistema
 * - Deadlocks
 * - Informações da JVM
 */
@Component("threadPool")
public class ThreadPoolHealthIndicator implements HealthIndicator {

    private final ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();

    @Override
    public Health health() {
        try {
            Runtime runtime = Runtime.getRuntime();

            // Informações básicas do sistema
            int availableProcessors = runtime.availableProcessors();
            long totalMemory = runtime.totalMemory();
            long freeMemory = runtime.freeMemory();
            long maxMemory = runtime.maxMemory();
            long usedMemory = totalMemory - freeMemory;

            // Informações sobre threads
            int activeThreadCount = Thread.activeCount();
            long totalStartedThreadCount = threadMXBean.getTotalStartedThreadCount();
            long[] deadlockedThreads = threadMXBean.findDeadlockedThreads();
            boolean hasDeadlocks = deadlockedThreads != null;

            // Thread contention monitoring
            boolean contentionMonitoringEnabled = threadMXBean.isThreadContentionMonitoringEnabled();
            if (threadMXBean.isThreadContentionMonitoringSupported() && !contentionMonitoringEnabled) {
                threadMXBean.setThreadContentionMonitoringEnabled(true);
            }

            Health.Builder healthBuilder = Health.up()
                .withDetail("availableProcessors", availableProcessors)
                .withDetail("activeThreadCount", activeThreadCount)
                .withDetail("totalStartedThreadCount", totalStartedThreadCount)
                .withDetail("hasDeadlocks", hasDeadlocks)
                .withDetail("contentionMonitoringEnabled", threadMXBean.isThreadContentionMonitoringEnabled())
                .withDetail("memoryInfo", Map.of(
                    "totalMB", totalMemory / 1024 / 1024,
                    "freeMB", freeMemory / 1024 / 1024,
                    "usedMB", usedMemory / 1024 / 1024,
                    "maxMB", maxMemory / 1024 / 1024,
                    "usagePercent", String.format("%.2f%%", (double) usedMemory / maxMemory * 100)
                ));

            // Adiciona informações de deadlock se existirem
            if (hasDeadlocks) {
                healthBuilder
                    .down()
                    .withDetail("deadlockedThreadCount", deadlockedThreads.length)
                    .withDetail("deadlockedThreadIds", deadlockedThreads)
                    .withDetail("reason", "Deadlocked threads detected!");
            }

            // Verifica se há muitas threads ativas (possível vazamento)
            if (activeThreadCount > availableProcessors * 100) {
                healthBuilder
                    .status("WARNING")
                    .withDetail("warning", "High thread count detected - possible thread leak");
            }

            return healthBuilder.build();

        } catch (Exception e) {
            return Health.down()
                .withDetail("error", e.getMessage())
                .withDetail("exception", e.getClass().getSimpleName())
                .build();
        }
    }
}

