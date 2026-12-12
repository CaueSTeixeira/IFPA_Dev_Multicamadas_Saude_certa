package br.edu.ifpa.saudecerta.auditoria.cliente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.ServerSocket;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import br.edu.ifpa.saudecerta.auditoria.ServicoDeAuditoriaFalso;
import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.AuditoriaSolicitada;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.RegistroAuditado;
import br.edu.ifpa.saudecerta.compartilhado.erro.ServicoIndisponivelException;

/** Cliente HTTP do Servico de Auditoria (ADR 0011), contra um servidor HTTP real e sem Spring. */
class TrilhaRemotaTest {

    private static final String CHAVE = "chave-de-teste";
    private static final AuditoriaSolicitada SOLICITACAO = new AuditoriaSolicitada(
            new EventoDeAuditoria("rafael", "PROFISSIONAL", "PRONTUARIO_LIDO", "Prontuário", 2L, 2L, "Leitura"),
            LocalDateTime.of(2026, 12, 12, 10, 15, 30));

    private ServicoDeAuditoriaFalso servico;

    @AfterEach
    void desligar() {
        if (servico != null) {
            servico.close();
        }
    }

    private static TrilhaRemota cliente(String url) {
        return new TrilhaRemota(RestClient.builder(), url, CHAVE, 300, 300);
    }

    @Test
    @DisplayName("gravar envia POST /api/registros com a chave e o instante do fato")
    void gravaComChave() throws Exception {
        servico = new ServicoDeAuditoriaFalso();
        cliente(servico.url()).gravar(SOLICITACAO);

        assertThat(servico.chamadas()).hasSize(1);
        ServicoDeAuditoriaFalso.Chamada chamada = servico.chamadas().get(0);
        assertThat(chamada.metodo()).isEqualTo("POST");
        assertThat(chamada.caminho()).isEqualTo("/api/registros");
        assertThat(chamada.chave()).isEqualTo(CHAVE);
        assertThat(chamada.corpo()).contains("\"acao\":\"PRONTUARIO_LIDO\"", "\"pacienteId\":2",
                "\"quando\":\"2026-12-12T10:15:30\"");
    }

    @Test
    @DisplayName("consulta repassa o pacienteId e converte a resposta")
    void consulta() throws Exception {
        servico = new ServicoDeAuditoriaFalso().responderConsulta("""
                [{"id":9,"quando":"2026-12-12T10:15:30","usuario":"rafael","perfil":"PROFISSIONAL",
                  "acao":"PRONTUARIO_LIDO","recurso":"Prontuário","recursoId":2,"pacienteId":2,"detalhe":"Leitura"}]
                """);
        List<RegistroAuditado> lista = cliente(servico.url()).recentes(2L);

        assertThat(servico.chamadas().get(0).caminho()).isEqualTo("/api/registros?pacienteId=2");
        assertThat(lista).singleElement().satisfies(r -> {
            assertThat(r.acao()).isEqualTo("PRONTUARIO_LIDO");
            assertThat(r.quando()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 15, 30));
        });
    }

    @Test
    @DisplayName("servico fora do ar: gravar lanca excecao (o ouvinte tenta de novo) e a consulta vira 503")
    void servicoForaDoAr() throws Exception {
        int portaFechada;
        try (ServerSocket socket = new ServerSocket(0)) {
            portaFechada = socket.getLocalPort();
        }
        TrilhaRemota trilha = cliente("http://127.0.0.1:" + portaFechada);

        assertThatThrownBy(() -> trilha.gravar(SOLICITACAO)).isInstanceOf(RestClientException.class);
        assertThatThrownBy(() -> trilha.recentes(null))
                .isInstanceOf(ServicoIndisponivelException.class)
                .hasMessageContaining("indisponível");
    }

    @Test
    @DisplayName("servico lento: o timeout corta a espera em vez de prender a requisicao")
    void servicoLento() throws Exception {
        servico = new ServicoDeAuditoriaFalso().atrasar(3_000);
        long inicio = System.nanoTime();

        assertThatThrownBy(() -> cliente(servico.url()).recentes(null))
                .isInstanceOf(ServicoIndisponivelException.class);
        assertThat((System.nanoTime() - inicio) / 1_000_000).as("falha rapida").isLessThan(2_000);
    }

    @Test
    @DisplayName("chave recusada pelo servico (401) tambem aparece como servico indisponivel")
    void chaveRecusada() throws Exception {
        servico = new ServicoDeAuditoriaFalso().responderStatus(401);
        TrilhaRemota trilha = cliente(servico.url());

        assertThatThrownBy(() -> trilha.gravar(SOLICITACAO)).isInstanceOf(RestClientException.class);
        assertThatThrownBy(() -> trilha.recentes(null)).isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    @DisplayName("sem chave configurada, o monolito nem sobe no modo remoto")
    void exigeChave() {
        assertThatThrownBy(() -> new TrilhaRemota(RestClient.builder(), "http://127.0.0.1:1", " ", 300, 300))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AUDITORIA_CHAVE_API");
    }
}
