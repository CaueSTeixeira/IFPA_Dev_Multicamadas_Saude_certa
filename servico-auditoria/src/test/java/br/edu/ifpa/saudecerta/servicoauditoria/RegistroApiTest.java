package br.edu.ifpa.saudecerta.servicoauditoria;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import br.edu.ifpa.saudecerta.servicoauditoria.web.ChaveDeApiFilter;

/** A API propria do servico, de ponta a ponta, com banco em memoria. */
@SpringBootTest(properties = {"auditoria.chave-api=chave-de-teste",
        "spring.datasource.url=jdbc:h2:mem:auditoria_teste;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
class RegistroApiTest {

    private static final String CHAVE = "chave-de-teste";

    @Autowired
    private MockMvc mvc;

    private static String registro(long pacienteId, String acao) {
        return """
                {"quando":"2026-12-12T10:15:30","usuario":"rafael","perfil":"PROFISSIONAL",
                 "acao":"%s","recurso":"Prontuário","recursoId":%d,"pacienteId":%d,"detalhe":"Leitura"}
                """.formatted(acao, pacienteId, pacienteId);
    }

    @Test
    @DisplayName("sem a chave entre servicos, responde 401 e nao grava nada")
    void exigeChave() throws Exception {
        mvc.perform(post("/api/registros").contentType(MediaType.APPLICATION_JSON).content(registro(501, "PRONTUARIO_LIDO")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/registros").header(ChaveDeApiFilter.CABECALHO, "chave-errada"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/registros").param("pacienteId", "501").header(ChaveDeApiFilter.CABECALHO, CHAVE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("com a chave, grava (201) e a consulta por paciente devolve o registro")
    void gravaEConsulta() throws Exception {
        mvc.perform(post("/api/registros").header(ChaveDeApiFilter.CABECALHO, CHAVE)
                .contentType(MediaType.APPLICATION_JSON).content(registro(502, "PRONTUARIO_LIDO")))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber());

        mvc.perform(get("/api/registros").param("pacienteId", "502").header(ChaveDeApiFilter.CABECALHO, CHAVE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].acao").value("PRONTUARIO_LIDO"))
                .andExpect(jsonPath("$[0].usuario").value("rafael"))
                .andExpect(jsonPath("$[0].quando").value("2026-12-12T10:15:30"));
    }

    @Test
    @DisplayName("registro sem acao ou sem instante e recusado com 400")
    void validaEntrada() throws Exception {
        mvc.perform(post("/api/registros").header(ChaveDeApiFilter.CABECALHO, CHAVE)
                .contentType(MediaType.APPLICATION_JSON).content("{\"usuario\":\"ana\",\"pacienteId\":503}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("nao existe operacao de alterar ou excluir registro")
    void somenteAnexacao() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/registros")
                .header(ChaveDeApiFilter.CABECALHO, CHAVE))
                .andExpect(status().isMethodNotAllowed());
    }
}
