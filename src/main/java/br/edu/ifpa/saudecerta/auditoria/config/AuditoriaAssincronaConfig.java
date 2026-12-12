package br.edu.ifpa.saudecerta.auditoria.config;

import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Liga o @Async e cria a fila da auditoria (ADR 0010).
 *
 * - Uma thread so: os registros sao gravados na ordem em que foram pedidos.
 *   O volume de auditoria de uma clinica nao justifica paralelismo.
 * - Fila limitada: se lotar, quem pediu o registro grava ele mesmo
 *   (CallerRunsPolicy). A requisicao fica mais lenta, mas nada se perde.
 * - Ao desligar a aplicacao, espera a fila esvaziar (ate 10 s).
 */
@Configuration
@EnableAsync
@ConditionalOnProperty(name = "saudecerta.auditoria.modo", havingValue = "assincrona", matchIfMissing = true)
public class AuditoriaAssincronaConfig {

    @Bean
    public ThreadPoolTaskExecutor executorDaAuditoria(
            @Value("${saudecerta.auditoria.capacidade-da-fila:1000}") int capacidadeDaFila) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("auditoria-");
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(capacidadeDaFila);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        return executor;
    }
}
