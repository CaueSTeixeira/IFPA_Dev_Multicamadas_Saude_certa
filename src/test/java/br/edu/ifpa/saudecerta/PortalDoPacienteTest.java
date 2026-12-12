package br.edu.ifpa.saudecerta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Portal do paciente (missao E3-4), de ponta a ponta: login real, token real,
 * banco com os dados de demonstracao. O usuario "joana" e a paciente Joana.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PortalDoPacienteTest {

    private static final String SENHA = "saude123";

    /** Dia util daqui a 9 dias, longe dos dados de demonstracao e do FluxoDaClinicaTest. */
    private static final LocalDate DIA = diaUtil(LocalDate.now().plusDays(9));
    private static int sequencia;

    private static LocalDate diaUtil(LocalDate dia) {
        return dia.getDayOfWeek() == DayOfWeek.SUNDAY ? dia.plusDays(1) : dia;
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    private String joana;
    private String recepcao;
    private Long consultaDaJoana;
    private Long consultaDoMiguel;

    private String entrar(String login) throws Exception {
        String corpo = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("login", login, "senha", SENHA))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(corpo).get("token").asText();
    }

    private JsonNode chamar(org.springframework.test.web.servlet.RequestBuilder pedido, int statusEsperado)
            throws Exception {
        String corpo = mvc.perform(pedido).andExpect(status().is(statusEsperado))
                .andReturn().getResponse().getContentAsString();
        return corpo.isBlank() ? null : json.readTree(corpo);
    }

    private Long idDoPaciente(String nome) throws Exception {
        return chamar(get("/api/pacientes").param("busca", nome).header("Authorization", recepcao), 200)
                .get(0).get("id").asLong();
    }

    private Long agendar(Long pacienteId, int profissionalId, String inicio) throws Exception {
        String pedido = json.writeValueAsString(Map.of("pacienteId", pacienteId, "profissionalId", profissionalId,
                "inicio", inicio, "observacao", "Observação interna da recepção"));
        return chamar(post("/api/consultas").header("Authorization", recepcao)
                .contentType(MediaType.APPLICATION_JSON).content(pedido), 201).get("id").asLong();
    }

    private JsonNode minhasConsultas() throws Exception {
        return chamar(get("/api/portal/consultas").header("Authorization", joana), 200);
    }

    private static List<Long> ids(JsonNode lista) {
        List<Long> ids = new ArrayList<>();
        lista.forEach(c -> ids.add(c.get("id").asLong()));
        return ids;
    }

    private org.springframework.test.web.servlet.RequestBuilder cancelar(Long id, String token, String motivo)
            throws Exception {
        return post("/api/portal/consultas/" + id + "/cancelamento").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("motivo", motivo)));
    }

    @BeforeEach
    void prepararConsultas() throws Exception {
        joana = entrar("joana");
        recepcao = entrar("recepcao");
        // um horario diferente por teste (08:00, 08:30, ...), para os testes nao esbarrarem uns nos outros
        String inicio = DIA.atTime(8, 0).plusMinutes(30L * sequencia++).toString();
        consultaDaJoana = agendar(idDoPaciente("Joana Batista"), 1, inicio);
        consultaDoMiguel = agendar(idDoPaciente("Miguel Antônio"), 2, inicio);
    }

    @Test
    @DisplayName("a paciente ve as proprias consultas, futuras e passadas, e nenhuma de outro paciente")
    void veSoAsProprias() throws Exception {
        JsonNode lista = minhasConsultas();

        assertThat(ids(lista)).contains(consultaDaJoana).doesNotContain(consultaDoMiguel);
        List<String> situacoes = new ArrayList<>();
        lista.forEach(c -> situacoes.add(c.get("status").asText()));
        assertThat(situacoes).as("historico (dados de demonstracao) e futuras").contains("REALIZADA", "AGENDADA");
    }

    @Test
    @DisplayName("o portal nao traz dado clinico nem interno: evolucao, conduta, alertas, observacao")
    void semDadoClinico() throws Exception {
        String corpo = minhasConsultas().toString();

        assertThat(corpo).doesNotContain("evolucao", "conduta", "queixa", "alertas", "Alergia", "observacao",
                "Observação interna", "pacienteId", "Cefaleia");
    }

    @Test
    @DisplayName("trocar o numero na URL nao da acesso a consulta de outro paciente: 404 e nada muda")
    void naoCancelaConsultaDeOutroPaciente() throws Exception {
        chamar(cancelar(consultaDoMiguel, joana, "Tentando cancelar a do vizinho"), 404);
        chamar(cancelar(999_999L, joana, "Consulta que nao existe"), 404);

        JsonNode agenda = chamar(get("/api/agenda").param("data", DIA.toString()).header("Authorization", recepcao), 200);
        agenda.forEach(c -> {
            if (c.get("id").asLong() == consultaDoMiguel) {
                assertThat(c.get("status").asText()).isEqualTo("AGENDADA");
            }
        });
    }

    @Test
    @DisplayName("a paciente cancela uma consulta futura sua com motivo, e o cancelamento e auditado")
    void cancelaFuturaComMotivo() throws Exception {
        chamar(post("/api/portal/consultas/" + consultaDaJoana + "/cancelamento").header("Authorization", joana)
                .contentType(MediaType.APPLICATION_JSON).content("{}"), 400);

        JsonNode cancelada = chamar(cancelar(consultaDaJoana, joana, "Vou viajar"), 200);

        assertThat(cancelada.get("status").asText()).isEqualTo("CANCELADA");
        assertThat(cancelada.get("motivoCancelamento").asText()).isEqualTo("Vou viajar");
        assertThat(cancelada.get("podeCancelar").asBoolean()).isFalse();
        String admin = entrar("admin");
        Long pacienteId = idDoPaciente("Joana Batista");
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(
                chamar(get("/api/auditoria").param("pacienteId", pacienteId.toString())
                        .header("Authorization", admin), 200).toString())
                .contains("Cancelada pelo próprio paciente no portal. Motivo: Vou viajar"));
    }

    @Test
    @DisplayName("consulta passada nao pode ser cancelada pelo portal")
    void naoCancelaPassada() throws Exception {
        Long realizada = null;
        for (JsonNode c : minhasConsultas()) {
            if (c.get("status").asText().equals("REALIZADA")) {
                realizada = c.get("id").asLong();
                assertThat(c.get("podeCancelar").asBoolean()).isFalse();
            }
        }
        assertThat(realizada).isNotNull();

        mvc.perform(cancelar(realizada, joana, "Quero cancelar o passado"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Só é possível cancelar consultas futuras."));
    }

    @Test
    @DisplayName("portal so para pacientes; paciente nao usa as rotas da recepcao")
    void perfis() throws Exception {
        chamar(get("/api/portal/consultas").header("Authorization", recepcao), 403);
        chamar(get("/api/portal/consultas"), 401);
        chamar(get("/api/agenda").param("data", LocalDate.now().toString()).header("Authorization", joana), 403);
        chamar(post("/api/consultas/" + consultaDoMiguel + "/cancelamento").header("Authorization", joana)
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"x\"}"), 403);
    }
}
