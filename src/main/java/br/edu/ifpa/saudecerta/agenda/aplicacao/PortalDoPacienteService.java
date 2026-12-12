package br.edu.ifpa.saudecerta.agenda.aplicacao;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.edu.ifpa.saudecerta.agenda.dominio.Consulta;
import br.edu.ifpa.saudecerta.agenda.dominio.StatusConsulta;
import br.edu.ifpa.saudecerta.auditoria.api.Auditoria;
import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;
import br.edu.ifpa.saudecerta.cadastro.api.CadastroFachada;
import br.edu.ifpa.saudecerta.cadastro.api.ProfissionalResumo;
import br.edu.ifpa.saudecerta.compartilhado.erro.AcessoNegadoException;
import br.edu.ifpa.saudecerta.compartilhado.erro.RecursoNaoEncontradoException;
import br.edu.ifpa.saudecerta.compartilhado.erro.RegraDeNegocioException;
import br.edu.ifpa.saudecerta.seguranca.api.Perfil;
import br.edu.ifpa.saudecerta.seguranca.api.UsuarioLogado;

/**
 * Casos de uso do portal do paciente (missao E3-4).
 *
 * O paciente NUNCA informa de quem sao as consultas: o pacienteId vem do
 * token (UsuarioLogado), assinado pelo servidor. Trocar o numero da consulta
 * na URL nao adianta: consulta de outro paciente responde 404, igual a uma
 * consulta que nao existe, para nao revelar nem que ela existe.
 */
@Service
@Transactional
public class PortalDoPacienteService {

    private final ConsultaRepositorio consultas;
    private final CadastroFachada cadastro;
    private final Auditoria auditoria;
    private final Clock relogio;

    public PortalDoPacienteService(ConsultaRepositorio consultas, CadastroFachada cadastro, Auditoria auditoria,
            Clock relogio) {
        this.consultas = consultas;
        this.cadastro = cadastro;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    /** Consultas futuras e passadas do paciente logado, da mais recente para a mais antiga. */
    @Transactional(readOnly = true)
    public List<ConsultaDoPortal> minhasConsultas(UsuarioLogado quem) {
        return paraOPortal(consultas.doPaciente(pacienteDe(quem)));
    }

    /** O paciente cancela uma consulta FUTURA sua, informando o motivo. */
    public ConsultaDoPortal cancelar(Long consultaId, String motivo, UsuarioLogado quem) {
        Long pacienteId = pacienteDe(quem);
        Consulta consulta = consultas.buscarPorId(consultaId)
                .filter(c -> c.getPacienteId().equals(pacienteId))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consulta " + consultaId + " não encontrada."));
        if (!consulta.getInicio().isAfter(agora())) {
            throw new RegraDeNegocioException("Só é possível cancelar consultas futuras.");
        }
        consulta.cancelar(motivo);
        Consulta salva = consultas.salvar(consulta);
        auditoria.registrar(new EventoDeAuditoria(quem.login(), quem.perfil().name(), "CONSULTA_CANCELADA",
                "Consulta", salva.getId(), salva.getPacienteId(),
                "Cancelada pelo próprio paciente no portal. Motivo: " + salva.getMotivoCancelamento()));
        return paraOPortal(List.of(salva)).get(0);
    }

    private static Long pacienteDe(UsuarioLogado quem) {
        if (!quem.tem(Perfil.PACIENTE) || quem.pacienteId() == null) {
            throw new AcessoNegadoException("O portal é exclusivo de pacientes.");
        }
        return quem.pacienteId();
    }

    private List<ConsultaDoPortal> paraOPortal(List<Consulta> lista) {
        Map<Long, ProfissionalResumo> profissionais = cadastro
                .profissionais(lista.stream().map(Consulta::getProfissionalId).collect(Collectors.toSet()));
        LocalDateTime agora = agora();
        return lista.stream().map(c -> {
            ProfissionalResumo m = profissionais.get(c.getProfissionalId());
            boolean podeCancelar = c.getInicio().isAfter(agora)
                    && (c.getStatus() == StatusConsulta.AGENDADA || c.getStatus() == StatusConsulta.CONFIRMADA);
            return new ConsultaDoPortal(c.getId(), c.getInicio(), c.getDuracaoMinutos(), c.getStatus().name(),
                    m == null ? "(profissional removido)" : m.nome(), m == null ? null : m.especialidade(),
                    c.getMotivoCancelamento(), podeCancelar);
        }).toList();
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }
}
