package br.edu.ifpa.saudecerta.agenda.aplicacao;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.edu.ifpa.saudecerta.agenda.api.AgendaFachada;
import br.edu.ifpa.saudecerta.agenda.api.ConsultaInfo;
import br.edu.ifpa.saudecerta.agenda.api.ContagemConsulta;
import br.edu.ifpa.saudecerta.agenda.dominio.Consulta;
import br.edu.ifpa.saudecerta.auditoria.api.Auditoria;
import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;
import br.edu.ifpa.saudecerta.cadastro.api.CadastroFachada;
import br.edu.ifpa.saudecerta.cadastro.api.PacienteResumo;
import br.edu.ifpa.saudecerta.cadastro.api.ProfissionalResumo;
import br.edu.ifpa.saudecerta.compartilhado.erro.ConflitoException;
import br.edu.ifpa.saudecerta.compartilhado.erro.RecursoNaoEncontradoException;
import br.edu.ifpa.saudecerta.compartilhado.erro.RegraDeNegocioException;
import br.edu.ifpa.saudecerta.seguranca.api.UsuarioLogado;

/**
 * Casos de uso da agenda. Esta camada ORQUESTRA: busca dados, chama o dominio
 * para decidir, salva e audita. As regras em si estao em Consulta.
 */
@Service
@Transactional
public class AgendaService implements AgendaFachada {

    private final ConsultaRepositorio consultas;
    private final CadastroFachada cadastro;
    private final Auditoria auditoria;
    private final Clock relogio;
    private final TravaDaAgenda trava;

    public AgendaService(ConsultaRepositorio consultas, CadastroFachada cadastro, Auditoria auditoria,
            Clock relogio, TravaDaAgenda trava) {
        this.consultas = consultas;
        this.cadastro = cadastro;
        this.auditoria = auditoria;
        this.relogio = relogio;
        this.trava = trava;
    }

    public ConsultaInfo agendar(NovaConsulta pedido, UsuarioLogado quem) {
        PacienteResumo paciente = cadastro.paciente(pedido.pacienteId()).filter(PacienteResumo::ativo)
                .orElseThrow(() -> new RegraDeNegocioException("Paciente não encontrado ou inativo."));
        ProfissionalResumo profissional = cadastro.profissional(pedido.profissionalId())
                .filter(ProfissionalResumo::ativo)
                .orElseThrow(() -> new RegraDeNegocioException("Profissional não encontrado ou inativo."));

        Consulta nova = Consulta.agendar(paciente.id(), profissional.id(), pedido.inicio(), pedido.observacao(),
                LocalDateTime.now(relogio));

        LocalDate dia = nova.getInicio().toLocalDate();
        // E3-5 / ADR 0013: sem a trava, duas requisicoes simultaneas passariam juntas pela
        // verificacao abaixo. Com ela, a segunda espera o commit da primeira e ve a consulta gravada.
        trava.travar(profissional.id(), paciente.id());
        if (consultas.doProfissionalNoDia(profissional.id(), dia).stream().anyMatch(nova::conflitaCom)) {
            throw new ConflitoException(profissional.nome() + " já tem consulta nesse horário.");
        }
        if (consultas.doPacienteNoDia(paciente.id(), dia).stream().anyMatch(nova::conflitaCom)) {
            throw new ConflitoException(paciente.nome() + " já tem outra consulta nesse horário.");
        }

        Consulta salva = consultas.salvar(nova);
        auditar(quem, "CONSULTA_AGENDADA", salva, "Consulta com " + profissional.nome() + " em " + salva.getInicio());
        return detalhar(List.of(salva)).get(0);
    }

    public ConsultaInfo confirmarChegada(Long id, UsuarioLogado quem) {
        Consulta consulta = obter(id);
        consulta.confirmarChegada();
        Consulta salva = consultas.salvar(consulta);
        auditar(quem, "CHEGADA_CONFIRMADA", salva, "Paciente aguardando atendimento");
        return detalhar(List.of(salva)).get(0);
    }

    public ConsultaInfo cancelar(Long id, String motivo, UsuarioLogado quem) {
        Consulta consulta = obter(id);
        consulta.cancelar(motivo);
        Consulta salva = consultas.salvar(consulta);
        auditar(quem, "CONSULTA_CANCELADA", salva, "Motivo: " + salva.getMotivoCancelamento());
        return detalhar(List.of(salva)).get(0);
    }

    /** Remarcação da mesma consulta, com checagem de conflito e auditoria. */
    public ConsultaInfo remarcar(Long id, LocalDateTime novoInicio, UsuarioLogado quem) {
        Consulta consulta = obter(id);
        cadastro.paciente(consulta.getPacienteId()).filter(PacienteResumo::ativo)
                .orElseThrow(() -> new RegraDeNegocioException("Paciente não encontrado ou inativo."));
        cadastro.profissional(consulta.getProfissionalId()).filter(ProfissionalResumo::ativo)
                .orElseThrow(() -> new RegraDeNegocioException("Profissional não encontrado ou inativo."));
        trava.travar(consulta.getProfissionalId(), consulta.getPacienteId());
        LocalDateTime anterior = consulta.getInicio();
        consulta.remarcar(novoInicio, LocalDateTime.now(relogio));
        LocalDate data = novoInicio.toLocalDate();
        if (consultas.doProfissionalNoDia(consulta.getProfissionalId(), data).stream().anyMatch(consulta::conflitaNaAgendaCom)) {
            throw new ConflitoException("O profissional já tem consulta nesse horário.");
        }
        if (consultas.doPacienteNoDia(consulta.getPacienteId(), data).stream().anyMatch(consulta::conflitaNaAgendaCom)) {
            throw new ConflitoException("O paciente já tem outra consulta nesse horário.");
        }
        Consulta salva = consultas.salvar(consulta);
        auditar(quem, "CONSULTA_REMARCADA", salva, "Horário anterior: " + anterior + "; novo horário: " + salva.getInicio());
        return detalhar(List.of(salva)).get(0);
    }

    public List<LocalTime> horariosLivres(Long profissionalId, LocalDate data) {
        return horariosLivres(profissionalId, data, null);
    }

    /** Horários disponíveis do profissional e, quando informado, também do paciente. */
    public List<LocalTime> horariosLivres(Long profissionalId, LocalDate data, Long pacienteId) {
        if (data.getDayOfWeek() == DayOfWeek.SUNDAY) return List.of();
        List<Consulta> ocupadas = new ArrayList<>(consultas.doProfissionalNoDia(profissionalId, data));
        if (pacienteId != null) ocupadas.addAll(consultas.doPacienteNoDia(pacienteId, data));
        LocalDateTime agora = LocalDateTime.now(relogio);
        List<LocalTime> livres = new ArrayList<>();
        for (LocalTime h = Consulta.ABERTURA; h.plusMinutes(Consulta.DURACAO_MINUTOS).compareTo(Consulta.FECHAMENTO) <= 0;
                h = h.plusMinutes(Consulta.DURACAO_MINUTOS)) {
            LocalDateTime inicio = data.atTime(h);
            if (!inicio.isAfter(agora)) continue;
            LocalDateTime fim = inicio.plusMinutes(Consulta.DURACAO_MINUTOS);
            if (ocupadas.stream().noneMatch(c -> c.ocupaHorario() && inicio.isBefore(c.fim()) && c.getInicio().isBefore(fim))) {
                livres.add(h);
            }
        }
        return livres;
    }

    // ---- AgendaFachada (uso por outros modulos) ----

    @Override
    public ConsultaInfo consulta(Long id) {
        return detalhar(List.of(obter(id))).get(0);
    }

    @Override
    public List<ConsultaInfo> consultasDoDia(LocalDate data, Long profissionalId) {
        List<Consulta> doDia = profissionalId == null
                ? consultas.doDia(data)
                : consultas.doProfissionalNoDia(profissionalId, data);
        return detalhar(doDia);
    }

    @Override
    public void iniciarAtendimento(Long consultaId) {
        Consulta consulta = obter(consultaId);
        consulta.iniciarAtendimento();
        consultas.salvar(consulta);
    }

    @Override
    public void concluir(Long consultaId) {
        Consulta consulta = obter(consultaId);
        consulta.concluir();
        consultas.salvar(consulta);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContagemConsulta> contarNoPeriodo(LocalDate de, LocalDate ate) {
        return consultas.contarNoPeriodo(de, ate);
    }

    // ---- apoio ----

    private Consulta obter(Long id) {
        return consultas.buscarPorId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consulta " + id + " não encontrada."));
    }

    /** Junta os nomes vindos do cadastro em duas consultas ao todo (e nao duas por consulta). */
    private List<ConsultaInfo> detalhar(List<Consulta> lista) {
        Map<Long, PacienteResumo> pacientes = cadastro
                .pacientes(lista.stream().map(Consulta::getPacienteId).collect(Collectors.toSet()));
        Map<Long, ProfissionalResumo> profissionais = cadastro
                .profissionais(lista.stream().map(Consulta::getProfissionalId).collect(Collectors.toSet()));
        return lista.stream()
                .sorted(Comparator.comparing(Consulta::getInicio))
                .map(c -> {
                    PacienteResumo p = pacientes.get(c.getPacienteId());
                    ProfissionalResumo m = profissionais.get(c.getProfissionalId());
                    return new ConsultaInfo(c.getId(), c.getInicio(), c.getDuracaoMinutos(), c.getStatus().name(),
                            c.getPacienteId(), p == null ? "(paciente removido)" : p.nome(),
                            p == null ? null : p.alertas(), c.getProfissionalId(),
                            m == null ? "(profissional removido)" : m.nome(),
                            m == null ? null : m.especialidade(), c.getObservacao(), c.getMotivoCancelamento());
                })
                .toList();
    }

    private void auditar(UsuarioLogado quem, String acao, Consulta consulta, String detalhe) {
        auditoria.registrar(new EventoDeAuditoria(quem.login(), quem.perfil().name(), acao, "Consulta",
                consulta.getId(), consulta.getPacienteId(), detalhe));
    }
}
