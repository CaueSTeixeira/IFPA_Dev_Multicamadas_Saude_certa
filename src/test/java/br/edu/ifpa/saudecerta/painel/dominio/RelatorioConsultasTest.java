package br.edu.ifpa.saudecerta.painel.dominio;

import static org.assertj.core.api.Assertions.*;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import br.edu.ifpa.saudecerta.compartilhado.erro.RegraDeNegocioException;
import br.edu.ifpa.saudecerta.painel.dominio.RelatorioConsultas.Parcela;

class RelatorioConsultasTest {
    private final LocalDate de = LocalDate.of(2024, 2, 29);

    @Test void aceitaMesmoDiaEUmAnoCalendario() {
        assertThat(new PeriodoRelatorio(de, de).ate()).isEqualTo(de);
        assertThat(new PeriodoRelatorio(de, de.plusYears(1)).ate()).isEqualTo(LocalDate.of(2025, 2, 28));
    }
    @Test void rejeitaPeriodoInvertido() {
        assertThatThrownBy(() -> new PeriodoRelatorio(de, de.minusDays(1)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("anterior");
    }
    @Test void rejeitaMaisDeUmAno() {
        assertThatThrownBy(() -> new PeriodoRelatorio(de, de.plusYears(1).plusDays(1)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("1 ano");
    }
    @Test void rejeitaDatasAusentes() {
        assertThatThrownBy(() -> new PeriodoRelatorio(null, de)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> new PeriodoRelatorio(de, null)).isInstanceOf(RegraDeNegocioException.class);
    }
    @Test void somaTodasAsSituacoesESeparaProfissionaisHomonimos() {
        var r = RelatorioConsultas.consolidar(new PeriodoRelatorio(de, de), List.of(
                new Parcela(1L, "Ana", "Clínica", "AGENDADA", 2),
                new Parcela(1L, "Ana", "Clínica", "CONFIRMADA", 1),
                new Parcela(2L, "Ana", "Clínica", "EM_ATENDIMENTO", 3),
                new Parcela(3L, "Bia", "Cardiologia", "REALIZADA", 4),
                new Parcela(3L, "Bia", "Cardiologia", "CANCELADA", 5)));
        assertThat(r.total()).isEqualTo(15);
        assertThat(r.porSituacao()).containsEntry("AGENDADA", 2L).containsEntry("CONFIRMADA", 1L)
                .containsEntry("EM_ATENDIMENTO", 3L).containsEntry("REALIZADA", 4L).containsEntry("CANCELADA", 5L);
        assertThat(r.porProfissional()).extracting(RelatorioConsultas.PorProfissional::total).containsExactly(3L, 3L, 9L);
        assertThat(r.porEspecialidade()).containsExactly(new RelatorioConsultas.PorEspecialidade("Cardiologia", 9),
                new RelatorioConsultas.PorEspecialidade("Clínica", 6));
    }
    @Test void periodoVazioTemCincoSituacoesZeradas() {
        var r = RelatorioConsultas.consolidar(new PeriodoRelatorio(de, de), List.of());
        assertThat(r.total()).isZero();
        assertThat(r.porSituacao()).hasSize(5).allSatisfy((s, n) -> assertThat(n).isZero());
        assertThat(r.porProfissional()).isEmpty();
        assertThat(r.porEspecialidade()).isEmpty();
    }
}
