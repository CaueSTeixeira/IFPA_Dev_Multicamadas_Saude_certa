package br.edu.ifpa.saudecerta.agenda;

import static br.edu.ifpa.saudecerta.agenda.CorridaDeAgendamento.pedido;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import br.edu.ifpa.saudecerta.agenda.aplicacao.AgendaService;
import br.edu.ifpa.saudecerta.agenda.aplicacao.ConsultaRepositorio;
import br.edu.ifpa.saudecerta.agenda.aplicacao.TravaDaAgenda;

/**
 * DEMONSTRA O PROBLEMA da missao E3-5: com a trava desligada (um mock que nao
 * faz nada), "verificar e depois gravar" deixa duas requisicoes simultaneas
 * marcarem o mesmo profissional no mesmo horario. Era assim antes da ADR 0013.
 */
@SpringBootTest
class ConflitoSemTravaTest {

    /** Segunda-feira distante, sem consultas dos dados de demonstracao. */
    private static final LocalDateTime HORARIO = LocalDate.of(2027, 3, 8).atTime(9, 0);

    @Autowired
    private AgendaService agenda;

    @MockitoSpyBean
    private ConsultaRepositorio consultas;

    @MockitoBean
    private TravaDaAgenda semTrava;

    @Test
    @DisplayName("sem trava, duas marcacoes simultaneas gravam o mesmo horario do mesmo profissional")
    void semTravaOConflitoPassa() throws Exception {
        CorridaDeAgendamento.instalarPorteira(consultas);

        var resultados = CorridaDeAgendamento.correr(agenda, pedido(1, 4, HORARIO), pedido(2, 4, HORARIO));

        assertThat(resultados).containsExactly("OK", "OK");
        assertThat(consultas.doProfissionalNoDia(4L, HORARIO.toLocalDate()))
                .as("duas consultas AGENDADAS no mesmo horario: a regra foi violada")
                .hasSize(2);
    }
}
