package br.edu.ifpa.saudecerta.auditoria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;

import br.edu.ifpa.saudecerta.auditoria.aplicacao.TrilhaDeAuditoria;
import br.edu.ifpa.saudecerta.auditoria.cliente.TrilhaRemota;

/**
 * O monolito no destino "remoto" (ADR 0011), de ponta a ponta: abrir um
 * prontuario faz o registro chegar ao Servico de Auditoria (aqui, um duble
 * HTTP real) com a chave entre servicos; a tela do ADMIN le a trilha de la;
 * com o servico fora do ar, a consulta responde 503.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuditoriaRemotaIntegracaoTest {

    private static final String CHAVE = "chave-de-integracao";
    private static final ServicoDeAuditoriaFalso SERVICO = iniciar();

    private static ServicoDeAuditoriaFalso iniciar() {
        try {
            return new ServicoDeAuditoriaFalso();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void apontarParaOServico(DynamicPropertyRegistry propriedades) {
        propriedades.add("saudecerta.auditoria.destino", () -> "remoto");
        propriedades.add("saudecerta.auditoria.servico.url", SERVICO::url);
        propriedades.add("saudecerta.auditoria.servico.chave-api", () -> CHAVE);
        propriedades.add("saudecerta.auditoria.pausa-entre-tentativas-ms", () -> "0");
    }

    @AfterAll
    static void desligar() {
        SERVICO.close();
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private TrilhaDeAuditoria trilha;

    private String entrar(String login) throws Exception {
        String corpo = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("login", login, "senha", "saude123"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(corpo).get("token").asText();
    }

    @Test
    @DisplayName("leitura de prontuario chega ao servico de auditoria, com a chave, e a tela le de la")
    void trilhaNoServico() throws Exception {
        assertThat(trilha).isInstanceOf(TrilhaRemota.class);

        mvc.perform(get("/api/pacientes/2/prontuario").header("Authorization", entrar("rafael")))
                .andExpect(status().isOk());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(SERVICO.chamadas())
                .anySatisfy(c -> {
                    assertThat(c.metodo()).isEqualTo("POST");
                    assertThat(c.chave()).isEqualTo(CHAVE);
                    assertThat(c.corpo()).contains("PRONTUARIO_LIDO", "\"usuario\":\"rafael\"");
                }));

        SERVICO.responderConsulta("""
                [{"id":1,"quando":"2026-12-12T10:15:30","usuario":"rafael","perfil":"PROFISSIONAL",
                  "acao":"PRONTUARIO_LIDO","recurso":"Prontuário","recursoId":2,"pacienteId":2,"detalhe":"Leitura"}]
                """);
        mvc.perform(get("/api/auditoria").param("pacienteId", "2").header("Authorization", entrar("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].acao").value("PRONTUARIO_LIDO"));
        assertThat(SERVICO.chamadas()).anySatisfy(c ->
                assertThat(c.caminho()).isEqualTo("/api/registros?pacienteId=2"));
    }

    @Test
    @DisplayName("com o servico respondendo erro, a operacao do usuario segue e a consulta da trilha responde 503")
    void servicoComFalha() throws Exception {
        SERVICO.responderStatus(500);
        try {
            mvc.perform(get("/api/pacientes/2/prontuario").header("Authorization", entrar("rafael")))
                    .andExpect(status().isOk());
            mvc.perform(get("/api/auditoria").header("Authorization", entrar("admin")))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("indisponível")));
        } finally {
            SERVICO.responderStatus(201);
        }
    }
}
