package com.murilonerdx.observante.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.embedded.tomcat.TomcatProtocolHandlerCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.support.TaskExecutorAdapter;
import org.springframework.scheduling.annotation.EnableAsync;

import java.util.concurrent.Executors;

/**
 * Configuração para Virtual Threads no Spring Boot
 * 
 * Esta classe configura o uso de Virtual Threads em diferentes pontos da aplicação:
 * - Tomcat HTTP request handling
 * - Async method execution
 * - Custom thread pools para comparação de performance
 */
@Configuration
@EnableAsync
public class VirtualThreadsConfiguration {
    @Value("${virtual.threads.pool:20}")
    private int poolSize;

    private static final Logger logger = LoggerFactory.getLogger(VirtualThreadsConfiguration.class);

	/**
     * Configura o Tomcat para usar Virtual Threads ao processar requisições HTTP
     * 
     * Isso substitui o pool de threads padrão do Tomcat por Virtual Threads,
     * permitindo que a aplicação processe milhares de requisições concorrentes
     * com uso mínimo de recursos do sistema.
     */
    @Bean
    public TomcatProtocolHandlerCustomizer<?> protocolHandlerVirtualThreadExecutorCustomizer() {
        return protocolHandler -> {
            logger.info("Configurando Tomcat para usar Virtual Threads");
            protocolHandler.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        };
    }

    /**
     * TaskExecutor para métodos @Async usando Virtual Threads
     * 
     * Este executor será usado quando métodos anotados com @Async forem executados,
     * aproveitando a natureza lightweight das Virtual Threads para operações assíncronas.
     */
    @Bean("virtualThreadTaskExecutor")
    public AsyncTaskExecutor asyncTaskExecutor() {
        logger.info("Criando Virtual Thread Task Executor");
        return new TaskExecutorAdapter(Executors.newVirtualThreadPerTaskExecutor());
    }

    /**
     * TaskExecutor tradicional para comparação de performance
     * 
     * Este executor usa platform threads tradicionais para permitir 
     * comparações de performance nos testes.
     */
    @Bean("platformThreadTaskExecutor") 
    public AsyncTaskExecutor platformThreadTaskExecutor() {
        logger.info("Criando Platform Thread Task Executor com pool fixo de 20 threads");
        return new TaskExecutorAdapter(Executors.newFixedThreadPool(poolSize));
    }

    /**
     * Executor para operações de I/O intensivas
     */
    @Bean("ioTaskExecutor")
    public AsyncTaskExecutor ioTaskExecutor() {
        logger.info("Criando I/O Task Executor com Virtual Threads");
        return new TaskExecutorAdapter(Executors.newVirtualThreadPerTaskExecutor());
    }

    /**
     * Executor para operações CPU intensivas (usa platform threads)
     */
    @Bean("cpuTaskExecutor")
    public AsyncTaskExecutor cpuTaskExecutor() {
        int cpuThreads = Runtime.getRuntime().availableProcessors();
        logger.info("Criando CPU Task Executor com {} platform threads", cpuThreads);
        return new TaskExecutorAdapter(Executors.newFixedThreadPool(cpuThreads));
    }
}