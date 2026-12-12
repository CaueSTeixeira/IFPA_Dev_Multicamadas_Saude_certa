package br.edu.ifpa.saudecerta.auditoria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import br.edu.ifpa.saudecerta.auditoria.api.Auditoria;
import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.AuditoriaAssincrona;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.TrilhaDeAuditoria;
import br.edu.ifpa.saudecerta.auditoria.persistencia.RegistroDeAuditoriaRepository;

/**
 * Prova que a auditoria saiu do caminho da requisicao (ADR 0010): quem chama
 * Auditoria.registrar nao espera a gravacao, que acontece em outra thread.
 */
@SpringBootTest
class AuditoriaAssincronaTest {

    private static final long PACIENTE = 990_001L;

    @Autowired
    private Auditoria auditoria;

    @Autowired
    private RegistroDeAuditoriaRepository registros;

    @MockitoSpyBean
    private TrilhaDeAuditoria gravador;

    @Test
    @DisplayName("o modo padrao e o assincrono")
    void modoPadrao() {
        assertThat(auditoria).isInstanceOf(AuditoriaAssincrona.class);
    }

    @Test
    @DisplayName("registrar() responde antes da gravacao, que roda na thread da auditoria")
    void naoEsperaAGravacao() throws Exception {
        CountDownLatch liberar = new CountDownLatch(1);
        AtomicReference<String> threadDaGravacao = new AtomicReference<>();
        doAnswer(chamada -> {
            threadDaGravacao.set(Thread.currentThread().getName());
            liberar.await(5, TimeUnit.SECONDS); // segura a gravacao, como um banco lento
            return chamada.callRealMethod();
        }).when(gravador).gravar(any());

        try {
            long inicio = System.nanoTime();
            auditoria.registrar(new EventoDeAuditoria("rafael", "PROFISSIONAL", "PRONTUARIO_LIDO", "Prontuário",
                    PACIENTE, PACIENTE, "Leitura de teste"));
            long esperouMs = (System.nanoTime() - inicio) / 1_000_000;

            // Se fosse sincrono, registrar() ficaria preso ate liberar.countDown().
            assertThat(esperouMs).as("registrar() nao espera a gravacao").isLessThan(1_000);
            assertThat(registros.findTop200ByPacienteIdOrderByQuandoDescIdDesc(PACIENTE)).isEmpty();
        } finally {
            liberar.countDown();
        }

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(registros.findTop200ByPacienteIdOrderByQuandoDescIdDesc(PACIENTE))
                        .extracting("acao").containsExactly("PRONTUARIO_LIDO"));
        assertThat(threadDaGravacao.get())
                .as("gravacao fora da thread da requisicao")
                .startsWith("auditoria-")
                .isNotEqualTo(Thread.currentThread().getName());
    }
}
