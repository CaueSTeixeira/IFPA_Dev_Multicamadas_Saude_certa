package br.edu.ifpa.saudecerta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;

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
 * Teste de INTEGRACAO: sobe a aplicacao inteira (com os dados de demonstracao)
 * e exercita a API de ponta a ponta, atravessando todas as camadas.
 * E mais lento que os testes de dominio - compare os tempos no relatorio.
 */
@SpringBootTest
@AutoConfigureMockMvc
class FluxoDaClinicaTest {

    private static final String SENHA = "saude123";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    private String entrar(String login) throws Exception {
        String corpo = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("login", login, "senha", SENHA))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(corpo).get("token").asText();
    }

    /** Trilha de auditoria de um paciente, lida pela API com o perfil de administrador. */
    private String auditoriaDoPaciente(int pacienteId, String tokenAdmin) throws Exception {
        return mvc.perform(get("/api/auditoria").param("pacienteId", String.valueOf(pacienteId))
                .header("Authorization", tokenAdmin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    /**
     * A auditoria e assincrona (ADR 0010): o registro e gravado em outra thread,
     * logo depois da resposta. Por isso o teste ESPERA (no maximo 5 s) em vez de
     * conferir imediatamente.
     */
    private void esperarNaAuditoria(int pacienteId, String... trechos) throws Exception {
        String admin = entrar("admin");
        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(auditoriaDoPaciente(pacienteId, admin)).contains(trechos));
    }

    /** Um dia util daqui a alguns dias, longe dos dados de demonstracao. */
    private static LocalDate diaUtilFuturo() {
        LocalDate dia = LocalDate.now().plusDays(5);
        return dia.getDayOfWeek() == DayOfWeek.SUNDAY ? dia.plusDays(1) : dia;
    }

    @Test
    @DisplayName("sem token, a API responde 401")
    void exigeAutenticacao() throws Exception {
        mvc.perform(get("/api/pacientes")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("senha errada responde 401")
    void recusaSenhaErrada() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("login", "admin", "senha", "errada"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("administrador nao le prontuario (403), profissional le (200)")
    void prontuarioRestritoAProfissionais() throws Exception {
        mvc.perform(get("/api/pacientes/1/prontuario").header("Authorization", entrar("admin")))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/pacientes/1/prontuario").header("Authorization", entrar("ana")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paciente.nome").exists());
    }

    @Test
    @DisplayName("ler um prontuario deixa rastro na auditoria")
    void leituraDeProntuarioEhAuditada() throws Exception {
        mvc.perform(get("/api/pacientes/2/prontuario").header("Authorization", entrar("rafael")))
                .andExpect(status().isOk());

        String admin = entrar("admin");
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            boolean registrado = false;
            for (JsonNode registro : json.readTree(auditoriaDoPaciente(2, admin))) {
                if ("PRONTUARIO_LIDO".equals(registro.get("acao").asText())
                        && "rafael".equals(registro.get("usuario").asText())) {
                    registrado = true;
                }
            }
            assertThat(registrado).as("leitura do prontuario registrada na auditoria").isTrue();
        });
    }

    @Test
    @DisplayName("recepcao agenda uma consulta (201) e o mesmo horario nao pode ser usado de novo (409)")
    void agendaEDetectaConflito() throws Exception {
        String recepcao = entrar("recepcao");
        String pedido = json.writeValueAsString(Map.of(
                "pacienteId", 3,
                "profissionalId", 4,
                "inicio", diaUtilFuturo() + "T10:00:00"));

        mvc.perform(post("/api/consultas").header("Authorization", recepcao)
                .contentType(MediaType.APPLICATION_JSON).content(pedido))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AGENDADA"));

        String outroPaciente = json.writeValueAsString(Map.of(
                "pacienteId", 6,
                "profissionalId", 4,
                "inicio", diaUtilFuturo() + "T10:00:00"));

        mvc.perform(post("/api/consultas").header("Authorization", recepcao)
                .contentType(MediaType.APPLICATION_JSON).content(outroPaciente))
                .andExpect(status().isConflict());
    }

        @Test
        @DisplayName("administrador consulta relatorios com sucesso")
        void administradorConsultaRelatorios() throws Exception {
        mvc.perform(get("/api/relatorios/consultas")
                .param("de", "2026-01-01")
                .param("ate", "2026-01-31")
                .header("Authorization", entrar("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber())
                .andExpect(jsonPath("$.porSituacao").exists())
                .andExpect(jsonPath("$.porProfissional").isArray())
                .andExpect(jsonPath("$.porEspecialidade").isArray());
        }

    @Test
    void remarcacaoConflitosAuditoriaEHorarioLiberado() throws Exception {
        String token = entrar("recepcao");
        LocalDate dia = diaUtilFuturo().plusWeeks(1);
        Long id = criarConsulta(token, 6, 1, dia + "T10:00:00");
        criarConsulta(token, 2, 1, dia + "T11:00:00");
        criarConsulta(token, 6, 2, dia + "T12:00:00");
        for (String horario : new String[]{"11:00:00", "12:00:00"}) {
            mvc.perform(put("/api/consultas/{id}/horario", id).header("Authorization", token)
                    .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("inicio", dia + "T" + horario))))
                    .andExpect(status().isConflict());
        }
        mvc.perform(post("/api/consultas/{id}/chegada", id).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(put("/api/consultas/{id}/horario", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("inicio", dia + "T13:00:00"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id.intValue()))
                .andExpect(jsonPath("$.status").value("AGENDADA"));
        String livres = mvc.perform(get("/api/agenda/horarios-livres").param("profissionalId", "1")
                .param("pacienteId", "6").param("data", dia.toString()).header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(livres).contains("10:00").doesNotContain("11:00", "12:00", "13:00");
        esperarNaAuditoria(6, "CONSULTA_REMARCADA", dia + "T10:00", dia + "T13:00");
    }

    private Long criarConsulta(String token, int paciente, int profissional, String inicio) throws Exception {
        String resposta = mvc.perform(post("/api/consultas").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                        "pacienteId", paciente, "profissionalId", profissional, "inicio", inicio))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(resposta).get("id").asLong();
    }

    @Test
    void prescricaoPersistidaComAutorizacaoAlergiaHistoricoEAuditoria() throws Exception {
        String ana = entrar("ana");
        String agenda = mvc.perform(get("/api/agenda").param("data", LocalDate.now().toString())
                .param("profissionalId", "1").header("Authorization", ana))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long consultaId = -1;
        for (JsonNode c : json.readTree(agenda)) {
            if (c.get("pacienteId").asLong() == 1 && c.get("status").asText().equals("CONFIRMADA")) consultaId = c.get("id").asLong();
        }
        assertThat(consultaId).isPositive();
        String atendimento = mvc.perform(post("/api/atendimentos").header("Authorization", ana)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("consultaId", consultaId))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(atendimento).get("id").asLong();
        String caminho = "/api/atendimentos/" + id + "/prescricoes";
        String permitido = json.writeValueAsString(Map.of("itens", java.util.List.of(Map.of(
                "medicamento", "Medicamento fictício A", "dose", "dose de teste", "posologia", "posologia de teste"))));
        String alergia = permitido.replace("Medicamento fictício A", "Dipirona 1 g");
        mvc.perform(post(caminho).header("Authorization", entrar("rafael")).contentType(MediaType.APPLICATION_JSON).content(permitido))
                .andExpect(status().isForbidden());
        mvc.perform(post(caminho).header("Authorization", ana).contentType(MediaType.APPLICATION_JSON).content(alergia))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post(caminho).header("Authorization", ana).contentType(MediaType.APPLICATION_JSON).content(permitido))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.itens[0].medicamento").value("Medicamento fictício A"));
        mvc.perform(get(caminho).header("Authorization", ana)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").exists());
        mvc.perform(get(caminho).header("Authorization", entrar("joana"))).andExpect(status().isForbidden());
        mvc.perform(get(caminho).header("Authorization", entrar("admin"))).andExpect(status().isForbidden());
        mvc.perform(get(caminho).header("Authorization", entrar("rafael"))).andExpect(status().isOk());
        mvc.perform(post(caminho).header("Authorization", entrar("admin")).contentType(MediaType.APPLICATION_JSON).content(permitido))
                .andExpect(status().isForbidden());
        mvc.perform(get(caminho).header("Authorization", entrar("recepcao"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/pacientes/2/prontuario").header("Authorization", entrar("joana"))).andExpect(status().isForbidden());
        String historico = mvc.perform(get("/api/pacientes/1/prontuario").header("Authorization", ana))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(historico).contains("Medicamento fictício A");
        mvc.perform(put("/api/atendimentos/{id}", id).header("Authorization", ana).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("evolucao", "Evolução de teste")))).andExpect(status().isOk());
        mvc.perform(post("/api/atendimentos/{id}/finalizacao", id).header("Authorization", ana)).andExpect(status().isOk());
        mvc.perform(post(caminho).header("Authorization", ana).contentType(MediaType.APPLICATION_JSON).content(permitido))
                .andExpect(status().isUnprocessableEntity());
        esperarNaAuditoria(1, "PRESCRICAO_EMITIDA", "PRESCRICAO_LIDA", "PRESCRICAO_NEGADA");
    }
}
