package br.edu.ifpa.saudecerta.prontuario.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import br.edu.ifpa.saudecerta.compartilhado.erro.AcessoNegadoException;
import br.edu.ifpa.saudecerta.compartilhado.erro.RegraDeNegocioException;
import br.edu.ifpa.saudecerta.dubles.AuditoriaEmMemoria;
import br.edu.ifpa.saudecerta.dubles.CadastroEmMemoria;
import br.edu.ifpa.saudecerta.prontuario.aplicacao.DublesDoProntuario.AgendaEmMemoria;
import br.edu.ifpa.saudecerta.prontuario.aplicacao.DublesDoProntuario.AtendimentosEmMemoria;
import br.edu.ifpa.saudecerta.prontuario.aplicacao.DublesDoProntuario.PrescricoesEmMemoria;
import br.edu.ifpa.saudecerta.prontuario.dominio.Prescricao;
import br.edu.ifpa.saudecerta.seguranca.api.Perfil;
import br.edu.ifpa.saudecerta.seguranca.api.UsuarioLogado;

/**
 * Caso de uso do prontuario SEM Spring e SEM banco (missao E3-6). As
 * dependencias (agenda, cadastro, auditoria, repositorios e relogio) sao
 * injetadas pelo construtor, como o Spring faria, mas aqui sao dubles.
 */
class ProntuarioServiceTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 14, 10, 0);
    private static final UsuarioLogado ANA = new UsuarioLogado("ana", "Dra. Ana", Perfil.PROFISSIONAL, 10L, null);
    private static final UsuarioLogado RAFAEL = new UsuarioLogado("rafael", "Dr. Rafael", Perfil.PROFISSIONAL, 20L, null);

    private final AtendimentosEmMemoria atendimentos = new AtendimentosEmMemoria();
    private final AgendaEmMemoria agenda = new AgendaEmMemoria().comConsulta(100, 1, 10, AGORA);
    private final AuditoriaEmMemoria auditoria = new AuditoriaEmMemoria();
    private final CadastroEmMemoria cadastro = new CadastroEmMemoria()
            .comPaciente(1, "Joana", "Alergia a dipirona", true)
            .comProfissional(10, "Dra. Ana", "Clínica Geral", true)
            .comProfissional(20, "Dr. Rafael", "Cardiologia", true);
    private final ProntuarioService prontuario = new ProntuarioService(atendimentos, agenda, cadastro, auditoria,
            Clock.fixed(AGORA.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()),
            new PrescricoesEmMemoria());

    @Test
    @DisplayName("so o profissional da consulta inicia o atendimento")
    void outroProfissionalNaoInicia() {
        assertThatThrownBy(() -> prontuario.iniciar(100L, RAFAEL)).isInstanceOf(AcessoNegadoException.class);
        assertThat(atendimentos.quantidade()).isZero();
        assertThat(agenda.chamadas).isEmpty();
    }

    @Test
    @DisplayName("iniciar avisa a agenda e audita; abrir de novo reaproveita o mesmo atendimento")
    void iniciaUmaVezSo() {
        AtendimentoInfo primeiro = prontuario.iniciar(100L, ANA);
        AtendimentoInfo segundo = prontuario.iniciar(100L, ANA);

        assertThat(segundo.id()).isEqualTo(primeiro.id());
        assertThat(primeiro.inicio()).isEqualTo(AGORA);
        assertThat(atendimentos.quantidade()).isEqualTo(1);
        assertThat(agenda.chamadas).containsExactly("iniciarAtendimento:100");
        assertThat(auditoria.acoes()).containsExactly("ATENDIMENTO_INICIADO", "PRONTUARIO_LIDO");
    }

    @Test
    @DisplayName("finalizar conclui a consulta na agenda; depois disso o atendimento e somente-leitura")
    void finalizadoEhImutavel() {
        Long id = prontuario.iniciar(100L, ANA).id();
        prontuario.registrar(id, new RegistroClinico("Dor de cabeça", "Melhora", "Repouso"), ANA);

        prontuario.finalizar(id, ANA);

        assertThat(agenda.chamadas).containsExactly("iniciarAtendimento:100", "concluir:100");
        assertThatThrownBy(() -> prontuario.registrar(id, new RegistroClinico("x", "y", "z"), ANA))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    @DisplayName("ler o historico do paciente deixa rastro na auditoria")
    void leituraAuditada() {
        prontuario.doPaciente(1L, RAFAEL);

        assertThat(auditoria.eventos()).singleElement().satisfies(e -> {
            assertThat(e.acao()).isEqualTo("PRONTUARIO_LIDO");
            assertThat(e.usuario()).isEqualTo("rafael");
            assertThat(e.pacienteId()).isEqualTo(1L);
        });
    }

    @Test
    @DisplayName("medicamento citado nos alertas e recusado e a tentativa fica auditada")
    void prescricaoComAlergia() {
        Long id = prontuario.iniciar(100L, ANA).id();

        assertThatThrownBy(() -> prontuario.prescrever(id,
                List.of(new Prescricao.Item("Dipirona 1 g", "1 comprimido", "6/6 h")), ANA))
                .isInstanceOf(RegraDeNegocioException.class);
        PrescricaoInfo emitida = prontuario.prescrever(id,
                List.of(new Prescricao.Item("Paracetamol 750 mg", "1 comprimido", "8/8 h")), ANA);

        assertThat(emitida.id()).isNotNull();
        assertThat(auditoria.acoes()).containsExactly("ATENDIMENTO_INICIADO", "PRESCRICAO_NEGADA", "PRESCRICAO_EMITIDA");
    }
}
