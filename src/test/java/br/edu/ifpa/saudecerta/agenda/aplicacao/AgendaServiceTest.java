package br.edu.ifpa.saudecerta.agenda.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import br.edu.ifpa.saudecerta.agenda.api.ConsultaInfo;
import br.edu.ifpa.saudecerta.compartilhado.erro.ConflitoException;
import br.edu.ifpa.saudecerta.compartilhado.erro.RegraDeNegocioException;
import br.edu.ifpa.saudecerta.dubles.AuditoriaEmMemoria;
import br.edu.ifpa.saudecerta.dubles.CadastroEmMemoria;
import br.edu.ifpa.saudecerta.seguranca.api.Perfil;
import br.edu.ifpa.saudecerta.seguranca.api.UsuarioLogado;

/**
 * Caso de uso da agenda SEM Spring e SEM banco (missao E3-6): o AgendaService
 * recebe, pelo construtor, um repositorio em memoria, um cadastro e uma
 * auditoria de mentira e um relogio parado. E a injecao de dependencias que
 * torna isso possivel. Compare o tempo com o FluxoDaClinicaTest.
 */
class AgendaServiceTest {

    /** Segunda-feira, 14/12/2026, 08:00 - o "agora" de todos os testes. */
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 14, 8, 0);
    private static final LocalDate HOJE = AGORA.toLocalDate();
    private static final LocalDate AMANHA = HOJE.plusDays(1);
    private static final UsuarioLogado RECEPCAO = new UsuarioLogado("recepcao", "Recepção", Perfil.RECEPCAO, null, null);

    private final ConsultaRepositorioEmMemoria consultas = new ConsultaRepositorioEmMemoria();
    private final AuditoriaEmMemoria auditoria = new AuditoriaEmMemoria();
    private final CadastroEmMemoria cadastro = new CadastroEmMemoria()
            .comPaciente(1, "Joana", null, true)
            .comPaciente(2, "Miguel", null, true)
            .comPaciente(3, "Inativa", null, false)
            .comProfissional(10, "Dra. Ana", "Clínica Geral", true)
            .comProfissional(20, "Dr. Rafael", "Cardiologia", true);
    /** Em memoria nao ha concorrencia: a trava so anota quem foi travado (a de verdade e testada no banco). */
    private final List<String> travas = new ArrayList<>();
    private final AgendaService agenda = new AgendaService(consultas, cadastro, auditoria,
            Clock.fixed(AGORA.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()),
            (profissional, paciente) -> travas.add(profissional + "/" + paciente));

    private ConsultaInfo agendar(long paciente, long profissional, LocalDateTime inicio) {
        return agenda.agendar(new NovaConsulta(paciente, profissional, inicio, null), RECEPCAO);
    }

    @Test
    @DisplayName("agendar grava a consulta como AGENDADA, com os nomes do cadastro, e audita")
    void agenda() {
        ConsultaInfo criada = agendar(1, 10, AMANHA.atTime(9, 0));

        assertThat(criada.id()).isNotNull();
        assertThat(criada.status()).isEqualTo("AGENDADA");
        assertThat(criada.paciente()).isEqualTo("Joana");
        assertThat(criada.profissional()).isEqualTo("Dra. Ana");
        assertThat(travas).as("agenda do profissional e do paciente travadas (ADR 0013)").containsExactly("10/1");
        assertThat(auditoria.acoes()).containsExactly("CONSULTA_AGENDADA");
    }

    @Test
    @DisplayName("mesmo profissional no mesmo horario: conflito, nada e gravado nem auditado")
    void conflitoDoProfissional() {
        agendar(1, 10, AMANHA.atTime(9, 0));

        assertThatThrownBy(() -> agendar(2, 10, AMANHA.atTime(9, 0)))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("Dra. Ana");
        assertThat(consultas.quantidade()).isEqualTo(1);
        assertThat(auditoria.acoes()).containsExactly("CONSULTA_AGENDADA");
    }

    @Test
    @DisplayName("mesmo paciente com dois profissionais no mesmo horario: conflito")
    void conflitoDoPaciente() {
        agendar(1, 10, AMANHA.atTime(9, 0));

        assertThatThrownBy(() -> agendar(1, 20, AMANHA.atTime(9, 0)))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("Joana");
    }

    @Test
    @DisplayName("paciente inativo nao pode ser agendado")
    void pacienteInativo() {
        assertThatThrownBy(() -> agendar(3, 10, AMANHA.atTime(9, 0)))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(consultas.quantidade()).isZero();
    }

    @Test
    @DisplayName("horarios livres de hoje usam o relogio injetado: nada antes das 08:00 parado")
    void horariosLivresRespeitamORelogio() {
        assertThat(agenda.horariosLivres(10L, HOJE))
                .doesNotContain(LocalTime.of(7, 0), LocalTime.of(7, 30), LocalTime.of(8, 0))
                .contains(LocalTime.of(8, 30), LocalTime.of(18, 30));
        assertThat(agenda.horariosLivres(10L, HOJE.plusDays(6))).as("domingo").isEmpty();
    }

    @Test
    @DisplayName("remarcar preserva o ID, libera o horario antigo e audita os dois horarios")
    void remarca() {
        ConsultaInfo criada = agendar(1, 10, AMANHA.atTime(9, 0));

        ConsultaInfo remarcada = agenda.remarcar(criada.id(), AMANHA.atTime(14, 0), RECEPCAO);

        assertThat(remarcada.id()).isEqualTo(criada.id());
        assertThat(agenda.horariosLivres(10L, AMANHA)).contains(LocalTime.of(9, 0)).doesNotContain(LocalTime.of(14, 0));
        assertThat(auditoria.eventos().get(1).detalhe()).contains("T09:00", "T14:00");
    }

    @Test
    @DisplayName("cancelar libera o horario e registra o motivo na auditoria")
    void cancela() {
        ConsultaInfo criada = agendar(1, 10, AMANHA.atTime(9, 0));

        agenda.cancelar(criada.id(), "Paciente viajou", RECEPCAO);

        assertThat(agenda.horariosLivres(10L, AMANHA)).contains(LocalTime.of(9, 0));
        assertThat(auditoria.eventos().get(1).acao()).isEqualTo("CONSULTA_CANCELADA");
        assertThat(auditoria.eventos().get(1).detalhe()).contains("Paciente viajou");
    }
}
