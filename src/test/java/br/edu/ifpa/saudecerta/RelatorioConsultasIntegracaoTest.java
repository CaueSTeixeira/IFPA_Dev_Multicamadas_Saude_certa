package br.edu.ifpa.saudecerta;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class RelatorioConsultasIntegracaoTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired Clock relogio;

    private String token(String login) throws Exception {
        var resposta = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("login", login, "senha", "saude123"))))
                .andExpect(status().isOk()).andReturn().getResponse();
        return "Bearer " + json.readTree(resposta.getContentAsString()).get("token").asText();
    }
    @Test void agrupaDadosDemoEIncluiOsDoisLimites() throws Exception {
        LocalDate hoje = LocalDate.now(relogio);
        var resposta = mvc.perform(get("/api/relatorios/consultas").header("Authorization", token("admin"))
                .param("de", hoje.minusDays(62).toString()).param("ate", hoje.minusDays(20).toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.porSituacao.REALIZADA").value(3))
                .andExpect(jsonPath("$.porSituacao.AGENDADA").value(0))
                .andExpect(jsonPath("$.porProfissional.length()").value(2))
                .andExpect(jsonPath("$.porEspecialidade[0].especialidade").value("Cardiologia"))
                .andExpect(jsonPath("$.porEspecialidade[0].total").value(1))
                .andExpect(jsonPath("$.porEspecialidade[1].total").value(2))
                .andExpect(header().exists("X-Raio-X")).andReturn().getResponse();
        assertThat(resposta.getContentAsString()).doesNotContain("pacienteId", "alertasDoPaciente", "Joana", "evolucao");
    }
    @Test void intervaloVazio() throws Exception {
        mvc.perform(get("/api/relatorios/consultas").header("Authorization", token("admin"))
                .param("de", "2000-01-01").param("ate", "2000-01-01"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.porProfissional.length()").value(0))
                .andExpect(jsonPath("$.porEspecialidade.length()").value(0));
    }
    @Test void periodosInvalidos() throws Exception {
        String admin = token("admin");
        mvc.perform(get("/api/relatorios/consultas").header("Authorization", admin)
                .param("de", "2026-02-01").param("ate", "2026-01-01"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.detail").exists());
        mvc.perform(get("/api/relatorios/consultas").header("Authorization", admin)
                .param("de", "2025-01-01").param("ate", "2026-01-02"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/api/relatorios/consultas").header("Authorization", admin)
                .param("de", "invalida").param("ate", "2026-01-01")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/relatorios/consultas").header("Authorization", admin))
                .andExpect(status().isUnprocessableEntity());
    }
    @Test void somenteAdminPodeConsultar() throws Exception {
        var caminho = "/api/relatorios/consultas?de=2026-01-01&ate=2026-01-01";
        mvc.perform(get(caminho)).andExpect(status().isUnauthorized());
        for (String login : java.util.List.of("recepcao", "ana", "joana")) {
            mvc.perform(get(caminho).header("Authorization", token(login))).andExpect(status().isForbidden());
        }
    }
}
