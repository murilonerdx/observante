# Dockerfile para aplicação Spring Boot com Virtual Threads
FROM openjdk:21-jdk-slim

# Metadados
LABEL maintainer="Advanced Spring Boot Demo"
LABEL version="1.0.0"
LABEL description="Spring Boot application with Virtual Threads, Locks, Metrics and Observability"

# Configurações do sistema
RUN apt-get update && apt-get install -y     curl     && rm -rf /var/lib/apt/lists/*

# Diretório de trabalho
WORKDIR /app

# Copia arquivos do Maven
COPY pom.xml .
COPY src ./src

# Instala Maven e constrói a aplicação
RUN apt-get update && apt-get install -y maven     && mvn clean package -DskipTests     && mv target/*.jar app.jar     && apt-get remove -y maven     && apt-get autoremove -y     && rm -rf /var/lib/apt/lists/*     && rm -rf ~/.m2

# Cria usuário não-root
RUN addgroup --system spring && adduser --system spring --ingroup spring
USER spring:spring

# Expõe porta
EXPOSE 8080

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3     CMD curl -f http://localhost:8080/actuator/health || exit 1

# JVM options otimizadas para Virtual Threads
ENV JAVA_OPTS="-XX:+UseZGC                -XX:+UnlockExperimentalVMOptions                -Xms512m                -Xmx1g                -Djdk.virtualThreadScheduler.parallelism=4                -Djdk.virtualThreadScheduler.maxPoolSize=256"

# Comando de inicialização
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]