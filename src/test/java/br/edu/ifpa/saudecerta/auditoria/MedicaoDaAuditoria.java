package br.edu.ifpa.saudecerta.auditoria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;

import br.edu.ifpa.saudecerta.compartilhado.raiox.Passo;
import br.edu.ifpa.saudecerta.compartilhado.raiox.RaioXArmazem;
import br.edu.ifpa.saudecerta.compartilhado.raiox.RaioXFilter;
import br.edu.ifpa.saudecerta.compartilhado.raiox.Rastro;

/**
 * Experimento da ADR 0010: quanto a auditoria pesa em uma leitura de prontuario,
 * medido pelo Raio-X. As subclasses fixam o modo (sincrona ou assincrona).
 *
 * Opt-in, para nao pesar no build normal:
 *   mvn test -Dsaudecerta.benchmark=true -Dtest="Auditoria*RaioXTest"
 */
abstract class MedicaoDaAuditoria {

    private static final int AQUECIMENTO = 50;
    private static final int RODADAS = 300;
    private static final Set<String> AUDITORIA = Set.of("AuditoriaSincrona", "AuditoriaAssincrona");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private RaioXArmazem armazem;

    protected abstract String modo();

    @Test
    void medeLeituraDeProntuario() throws Exception {
        String token = entrar("rafael");
        for (int i = 0; i < AQUECIMENTO; i++) {
            lerProntuario(token);
        }
        List<Double> totais = new ArrayList<>();
        List<Double> naAuditoria = new ArrayList<>();
        for (int i = 0; i < RODADAS; i++) {
            Rastro rastro = lerProntuario(token);
            totais.add(rastro.getDuracaoMs());
            naAuditoria.add(rastro.getPassos().stream()
                    .filter(p -> AUDITORIA.contains(p.getComponente()))
                    .mapToDouble(Passo::getDuracaoMs).sum());
        }
        System.out.printf("Raio-X auditoria %s (%d leituras de prontuario): requisicao mediana %.2f ms, p95 %.2f ms;"
                + " tempo dentro da auditoria mediana %.3f ms, p95 %.3f ms%n", modo(), RODADAS,
                percentil(totais, 50), percentil(totais, 95), percentil(naAuditoria, 50), percentil(naAuditoria, 95));
    }

    private Rastro lerProntuario(String token) throws Exception {
        String id = mvc.perform(get("/api/pacientes/2/prontuario").header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getHeader(RaioXFilter.CABECALHO);
        Rastro rastro = armazem.buscar(id).orElseThrow();
        assertThat(rastro.getPassos()).isNotEmpty();
        return rastro;
    }

    private String entrar(String login) throws Exception {
        String corpo = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("login", login, "senha", "saude123"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(corpo).get("token").asText();
    }

    private static double percentil(List<Double> valores, int p) {
        List<Double> ordenados = new ArrayList<>(valores);
        ordenados.sort(Double::compareTo);
        int indice = (int) Math.ceil(p / 100.0 * ordenados.size()) - 1;
        return ordenados.get(Math.max(0, indice));
    }
}
