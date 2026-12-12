package br.edu.ifpa.saudecerta.agenda;

import static br.edu.ifpa.saudecerta.agenda.CorridaDeAgendamento.pedido;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import br.edu.ifpa.saudecerta.agenda.adaptador.persistencia.TravaPessimista;
import br.edu.ifpa.saudecerta.agenda.aplicacao.AgendaService;
import br.edu.ifpa.saudecerta.agenda.aplicacao.ConsultaRepositorio;
import br.edu.ifpa.saudecerta.agenda.aplicacao.TravaDaAgenda;

/**
 * A CORRECAO da missao E3-5 (ADR 0013): com o bloqueio pessimista no banco,
 * a mesma corrida do ConflitoSemTravaTest termina com uma consulta gravada e
 * a outra recusada com 409.
 */
@SpringBootTest
class ConflitoConcorrenteTest {

    @Autowired
    private AgendaService agenda;

    @Autowired
    private TravaDaAgenda trava;

    @MockitoSpyBean
    private ConsultaRepositorio consultas;

    @Test
    @DisplayName("mesmo profissional, mesmo horario, ao mesmo tempo: uma grava, a outra recebe conflito")
    void mesmoProfissional() throws Exception {
        assertThat(trava).isInstanceOf(TravaPessimista.class);
        LocalDateTime horario = LocalDate.of(2027, 3, 1).atTime(9, 0);
        CorridaDeAgendamento.instalarPorteira(consultas);

        var resultados = CorridaDeAgendamento.correr(agenda, pedido(1, 4, horario), pedido(2, 4, horario));

        assertThat(resultados).containsExactlyInAnyOrder("OK", "CONFLITO");
        assertThat(consultas.doProfissionalNoDia(4L, horario.toLocalDate())).hasSize(1);
    }

    @Test
    @DisplayName("mesmo paciente com dois profissionais, ao mesmo tempo: uma grava, a outra recebe conflito")
    void mesmoPaciente() throws Exception {
        LocalDateTime horario = LocalDate.of(2027, 3, 2).atTime(9, 0);
        CorridaDeAgendamento.instalarPorteira(consultas);

        var resultados = CorridaDeAgendamento.correr(agenda, pedido(3, 3, horario), pedido(3, 4, horario));

        assertThat(resultados).containsExactlyInAnyOrder("OK", "CONFLITO");
        assertThat(consultas.doPacienteNoDia(3L, horario.toLocalDate())).hasSize(1);
    }

    @Test
    @DisplayName("agendas diferentes nao esperam uma pela outra: as duas gravam")
    void agendasDiferentes() throws Exception {
        LocalDateTime horario = LocalDate.of(2027, 3, 3).atTime(9, 0);

        var resultados = CorridaDeAgendamento.correr(agenda, pedido(1, 3, horario), pedido(2, 4, horario));

        assertThat(resultados).containsExactly("OK", "OK");
    }
}
