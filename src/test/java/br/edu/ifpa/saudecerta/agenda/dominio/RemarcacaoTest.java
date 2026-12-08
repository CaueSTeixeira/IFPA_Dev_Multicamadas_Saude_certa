package br.edu.ifpa.saudecerta.agenda.dominio;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import br.edu.ifpa.saudecerta.compartilhado.erro.RegraDeNegocioException;
class RemarcacaoTest {
    private static final LocalDateTime AGORA = LocalDateTime.of(2026,11,16,8,0);
    private static final LocalDateTime ANTIGO = AGORA.plusDays(2);
    private static final LocalDateTime NOVO = ANTIGO.plusHours(2);
    private Consulta consulta(StatusConsulta status) {
        return Consulta.reconstituir(1L, 2L, 3L, ANTIGO, 30, status, "observação", null);
    }
    @Test void mantemIdentidadeERetornaAgendada() {
        for (StatusConsulta status : new StatusConsulta[]{StatusConsulta.AGENDADA, StatusConsulta.CONFIRMADA}) {
            Consulta c = consulta(status);
            c.remarcar(NOVO, AGORA);
            assertThat(c.getId()).isEqualTo(1L);
            assertThat(c.getInicio()).isEqualTo(NOVO);
            assertThat(c.getStatus()).isEqualTo(StatusConsulta.AGENDADA);
            assertThat(c.getObservacao()).isEqualTo("observação");
        }
    }
    @Test void recusaStatusInvalidos() {
        for (StatusConsulta status : new StatusConsulta[]{StatusConsulta.CANCELADA, StatusConsulta.EM_ATENDIMENTO, StatusConsulta.REALIZADA}) {
            assertThatThrownBy(() -> consulta(status).remarcar(NOVO, AGORA)).isInstanceOf(RegraDeNegocioException.class);
        }
    }
    @Test void validaNovoHorario() {
        Consulta c = consulta(StatusConsulta.AGENDADA);
        for (LocalDateTime invalido : new LocalDateTime[]{null, AGORA, AGORA.minusHours(1), ANTIGO, NOVO.plusMinutes(15), NOVO.withHour(6), NOVO.withHour(19), AGORA.plusDays(6).withHour(10), NOVO.plusSeconds(1)}) {
            assertThatThrownBy(() -> c.remarcar(invalido, AGORA)).isInstanceOf(RegraDeNegocioException.class);
            assertThat(c.getInicio()).isEqualTo(ANTIGO);
        }
        c.remarcar(NOVO.withHour(18).withMinute(30), AGORA);
        assertThat(c.fim().getHour()).isEqualTo(19);
    }
    @Test void permiteRemarcarComMenosDe24Horas() {
        Consulta c = consulta(StatusConsulta.AGENDADA);
        c.remarcar(NOVO, ANTIGO.minusHours(1));
        assertThat(c.getInicio()).isEqualTo(NOVO);
    }
    @Test void conflitoProfissionalPacienteESemAutoconflito() {
        Consulta c = consulta(StatusConsulta.AGENDADA);
        c.remarcar(NOVO, AGORA);
        assertThat(c.conflitaNaAgendaCom(Consulta.reconstituir(1L,2L,3L,NOVO,30,StatusConsulta.AGENDADA,null,null))).isFalse();
        assertThat(c.conflitaNaAgendaCom(Consulta.agendar(8L,3L,NOVO,null,AGORA))).isTrue();
        assertThat(c.conflitaNaAgendaCom(Consulta.agendar(2L,8L,NOVO,null,AGORA))).isTrue();
        assertThat(c.conflitaNaAgendaCom(Consulta.agendar(8L,8L,NOVO,null,AGORA))).isFalse();
        assertThat(c.conflitaNaAgendaCom(Consulta.agendar(8L,3L,NOVO.plusMinutes(30),null,AGORA))).isFalse();
        Consulta cancelada = Consulta.agendar(8L,3L,NOVO,null,AGORA); cancelada.cancelar("teste");
        assertThat(c.conflitaNaAgendaCom(cancelada)).isFalse();
    }
}
