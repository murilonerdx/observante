package com.murilonerdx.observante.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.aop.ObservedAspect;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Configuração de observabilidade com métricas customizadas e tracing
 * Esta classe configura:
 * - Métricas personalizadas para Virtual Threads
 * - Timers para medição de performance
 * - Gauges para monitoramento em tempo real
 * - Aspectos para instrumentação automática
 */
@Getter
@Configuration
public class ObservabilityConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(ObservabilityConfiguration.class);

	// Getters para os contadores atômicos
	// Contadores atômicos para métricas em tempo real
    private final AtomicLong activeVirtualThreads = new AtomicLong(0);
    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong concurrentOperations = new AtomicLong(0);

    /**
     * Habilita instrumentação automática com @Observed
     */
    @Bean
    public ObservedAspect observedAspect(ObservationRegistry observationRegistry) {
        logger.info("Configurando ObservedAspect para instrumentação automática");
        return new ObservedAspect(observationRegistry);
    }

    /**
     * Contador de Virtual Threads criadas
     */
    @Bean
    public Counter virtualThreadCounter(MeterRegistry meterRegistry) {
        return Counter.builder("virtual.threads.created")
                .description("Total number of virtual threads created")
                .tag("thread.type", "virtual")
                .register(meterRegistry);
    }

    /**
     * Contador de Platform Threads criadas (para comparação)
     */
    @Bean 
    public Counter platformThreadCounter(MeterRegistry meterRegistry) {
        return Counter.builder("platform.threads.created")
                .description("Total number of platform threads created")
                .tag("thread.type", "platform")
                .register(meterRegistry);
    }

    /**
     * Timer para medição de duração de requisições HTTP
     */
    @Bean
    public Timer httpRequestTimer(MeterRegistry meterRegistry) {
        return Timer.builder("http.requests.duration")
                .description("HTTP request duration")
                .tag("method", "all")
                .register(meterRegistry);
    }

    /**
     * Timer para operações de lock
     */
    @Bean
    public Timer lockAcquisitionTimer(MeterRegistry meterRegistry) {
        return Timer.builder("lock.acquisition.time")
                .description("Time taken to acquire locks")
                .tag("lock.type", "all")
                .register(meterRegistry);
    }

    /**
     * Timer para operações assíncronas
     */
    @Bean
    public Timer asyncOperationTimer(MeterRegistry meterRegistry) {
        return Timer.builder("async.operation.duration")
                .description("Duration of async operations")
                .register(meterRegistry);
    }

    /**
     * Contador de erros por tipo
     */
    @Bean
    public Counter errorCounter(MeterRegistry meterRegistry) {
        return Counter.builder("application.errors")
                .description("Application errors by type")
                .tag("error.type", "unknown")
                .register(meterRegistry);
    }

    /**
     * Timer para medição de garbage collection impact
     */
    @Bean
    public Timer gcImpactTimer(MeterRegistry meterRegistry) {
        return Timer.builder("jvm.gc.impact")
                .description("Garbage collection impact on operations")
                .register(meterRegistry);
    }

}