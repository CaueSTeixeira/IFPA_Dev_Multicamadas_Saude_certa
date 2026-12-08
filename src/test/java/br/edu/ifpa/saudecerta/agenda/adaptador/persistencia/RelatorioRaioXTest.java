package br.edu.ifpa.saudecerta.agenda.adaptador.persistencia;

import static org.assertj.core.api.Assertions.assertThat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import br.edu.ifpa.saudecerta.agenda.aplicacao.ConsultaRepositorio;
import br.edu.ifpa.saudecerta.agenda.api.ContagemConsulta;
import br.edu.ifpa.saudecerta.agenda.dominio.StatusConsulta;
import br.edu.ifpa.saudecerta.compartilhado.raiox.MedicaoRaioX;

/** Experimento opt-in: nao torna o tempo do build normal dependente do benchmark. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:relatorio_benchmark;DB_CLOSE_DELAY=-1",
        "saudecerta.dados-demo=false", "saudecerta.raio-x.ativo=true"})
@EnabledIfSystemProperty(named = "saudecerta.benchmark", matches = "true")
class RelatorioRaioXTest {
    @Autowired ConsultaJpaRepository jpa;
    @Autowired ConsultaRepositorio porta;
    @Autowired JdbcTemplate jdbc;

    private record Chave(Long profissional, String situacao) {}
    private static final LocalDate DE = LocalDate.of(2025, 1, 1);
    private static final LocalDate ATE = DE.plusDays(364);

    @Test void comparaGroupByComAgregacaoJava() {
        List<Object[]> lote = new ArrayList<>();
        for (int i = 0; i < 50_000; i++) {
            lote.add(new Object[]{(long) (i % 10_000 + 1), (long) (i % 20 + 1),
                    java.sql.Timestamp.valueOf(DE.plusDays(i % 365).atTime(7, 0).plusMinutes(30L * (i % 24))),
                    30, StatusConsulta.values()[(i / 20) % 5].name()});
        }
        jdbc.batchUpdate("insert into consulta (paciente_id, profissional_id, inicio, duracao_minutos, status) values (?,?,?,?,?)", lote);
        for (int i = 0; i < 3; i++) { banco(); memoria(); }
        List<Double> temposBanco = new ArrayList<>(), temposJava = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            var a = i % 2 == 0 ? MedicaoRaioX.medir("GROUP BY", this::banco) : null;
            var b = MedicaoRaioX.medir("Java", this::memoria);
            if (a == null) a = MedicaoRaioX.medir("GROUP BY", this::banco);
            assertThat(a.resultado()).isEqualTo(b.resultado());
            assertThat(a.resultado().values().stream().mapToLong(Long::longValue).sum()).isEqualTo(50_000);
            assertThat(a.rastro().getPassos()).isNotEmpty();
            assertThat(b.rastro().getPassos()).isNotEmpty();
            temposBanco.add(a.rastro().getDuracaoMs()); temposJava.add(b.rastro().getDuracaoMs());
            System.out.printf("Raio-X rodada %d: GROUP BY %.2f ms; Java %.2f ms%n", i + 1,
                    a.rastro().getDuracaoMs(), b.rastro().getDuracaoMs());
        }
        temposBanco.sort(Double::compareTo); temposJava.sort(Double::compareTo);
        System.out.printf("Medianas (50 mil consultas): GROUP BY %.2f ms; Java %.2f ms%n", temposBanco.get(3), temposJava.get(3));
    }
    private Map<Chave, Long> banco() {
        Map<Chave, Long> mapa = new HashMap<>();
        for (ContagemConsulta c : porta.contarNoPeriodo(DE, ATE)) {
            mapa.put(new Chave(c.profissionalId(), c.status()), c.total());
        }
        return mapa;
    }
    private Map<Chave, Long> memoria() {
        Map<Chave, Long> mapa = new HashMap<>();
        for (ConsultaJpa linha : jpa.findByInicioBetweenOrderByInicio(DE.atStartOfDay(), ATE.atTime(LocalTime.of(23, 59, 59)))) {
            var c = linha.paraDominio();
            mapa.merge(new Chave(c.getProfissionalId(), c.getStatus().name()), 1L, Long::sum);
        }
        return mapa;
    }
}
