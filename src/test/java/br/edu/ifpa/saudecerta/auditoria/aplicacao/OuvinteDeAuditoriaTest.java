package br.edu.ifpa.saudecerta.auditoria.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;

/**
 * Politica de falha da auditoria assincrona (ADR 0010), testada SEM subir o
 * Spring: o gravador e um duble (Mockito) e a pausa entre tentativas e zero.
 */
@ExtendWith(OutputCaptureExtension.class)
class OuvinteDeAuditoriaTest {

    private final TrilhaDeAuditoria gravador = mock(TrilhaDeAuditoria.class);
    private final OuvinteDeAuditoria ouvinte = new OuvinteDeAuditoria(gravador, 0);
    private final AuditoriaSolicitada solicitacao = new AuditoriaSolicitada(
            new EventoDeAuditoria("ana", "PROFISSIONAL", "PRONTUARIO_LIDO", "Prontuário", 7L, 7L, "Leitura"),
            LocalDateTime.of(2026, 12, 12, 10, 0));

    @Test
    @DisplayName("grava na primeira tentativa quando o banco responde")
    void gravaDePrimeira() {
        assertThat(ouvinte.processar(solicitacao)).isTrue();
        verify(gravador, times(1)).gravar(solicitacao);
    }

    @Test
    @DisplayName("falha passageira: tenta de novo e grava")
    void tentaDeNovo() {
        doThrow(new IllegalStateException("banco ocupado"))
                .doThrow(new IllegalStateException("banco ocupado"))
                .doNothing()
                .when(gravador).gravar(any());

        assertThat(ouvinte.processar(solicitacao)).isTrue();
        verify(gravador, times(3)).gravar(solicitacao);
    }

    @Test
    @DisplayName("falha persistente: 3 tentativas e o evento completo vai para o log de falhas")
    void desisteERegistraNoLog(CapturedOutput saida) {
        doThrow(new IllegalStateException("banco fora do ar")).when(gravador).gravar(any());

        assertThat(ouvinte.processar(solicitacao)).isFalse();
        verify(gravador, times(OuvinteDeAuditoria.TENTATIVAS)).gravar(solicitacao);
        assertThat(saida.getAll())
                .contains("AUDITORIA NAO GRAVADA", "usuario=ana", "acao=PRONTUARIO_LIDO", "pacienteId=7");
    }

    @Test
    @DisplayName("sem falha, nada vai para o log de falhas")
    void semFalhaSemLog(CapturedOutput saida) {
        doNothing().when(gravador).gravar(any());
        ouvinte.processar(solicitacao);
        assertThat(saida.getAll()).doesNotContain("AUDITORIA NAO GRAVADA");
    }
}
