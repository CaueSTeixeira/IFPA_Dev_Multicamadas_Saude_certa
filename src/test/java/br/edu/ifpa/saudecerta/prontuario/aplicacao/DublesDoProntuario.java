package br.edu.ifpa.saudecerta.prontuario.aplicacao;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import br.edu.ifpa.saudecerta.agenda.api.AgendaFachada;
import br.edu.ifpa.saudecerta.agenda.api.ConsultaInfo;
import br.edu.ifpa.saudecerta.agenda.api.ContagemConsulta;
import br.edu.ifpa.saudecerta.compartilhado.erro.RecursoNaoEncontradoException;
import br.edu.ifpa.saudecerta.prontuario.dominio.Atendimento;
import br.edu.ifpa.saudecerta.prontuario.dominio.Prescricao;

/** Dubles em memoria das portas usadas pelo ProntuarioService (missao E3-6). */
final class DublesDoProntuario {

    private DublesDoProntuario() {
    }

    static class AtendimentosEmMemoria implements AtendimentoRepositorio {
        private final Map<Long, Atendimento> dados = new LinkedHashMap<>();
        private long proximoId = 1;

        @Override
        public Atendimento salvar(Atendimento a) {
            Atendimento salvo = a.getId() != null ? a
                    : Atendimento.reconstituir(proximoId++, a.getConsultaId(), a.getPacienteId(), a.getProfissionalId(),
                            a.getInicio(), a.getFim(), a.getQueixaPrincipal(), a.getEvolucao(), a.getConduta(),
                            a.getStatus());
            dados.put(salvo.getId(), salvo);
            return salvo;
        }

        @Override
        public Optional<Atendimento> buscarPorId(Long id) {
            return Optional.ofNullable(dados.get(id));
        }

        @Override
        public Optional<Atendimento> buscarPorIdParaAlterar(Long id) {
            return buscarPorId(id); // em memoria nao ha concorrencia a bloquear
        }

        @Override
        public Optional<Atendimento> buscarPorConsulta(Long consultaId) {
            return dados.values().stream().filter(a -> a.getConsultaId().equals(consultaId)).findFirst();
        }

        @Override
        public List<Atendimento> doPaciente(Long pacienteId) {
            return dados.values().stream().filter(a -> a.getPacienteId().equals(pacienteId))
                    .sorted(Comparator.comparing(Atendimento::getInicio).reversed()).toList();
        }

        int quantidade() {
            return dados.size();
        }
    }

    static class PrescricoesEmMemoria implements PrescricaoRepositorio {
        private final List<Prescricao> dados = new ArrayList<>();

        @Override
        public Prescricao salvar(Prescricao p) {
            Prescricao salva = Prescricao.reconstituir((long) dados.size() + 1, p.getAtendimentoId(), p.getDataEmissao(),
                    p.getItens());
            dados.add(salva);
            return salva;
        }

        @Override
        public List<Prescricao> doAtendimento(Long atendimentoId) {
            return dados.stream().filter(p -> p.getAtendimentoId().equals(atendimentoId)).toList();
        }
    }

    /** A agenda vista de fora: so o que a AgendaFachada oferece, e o registro das chamadas. */
    static class AgendaEmMemoria implements AgendaFachada {
        private final Map<Long, ConsultaInfo> consultas = new LinkedHashMap<>();
        final List<String> chamadas = new ArrayList<>();

        AgendaEmMemoria comConsulta(long id, long pacienteId, long profissionalId, LocalDateTime inicio) {
            consultas.put(id, new ConsultaInfo(id, inicio, 30, "CONFIRMADA", pacienteId, "Paciente " + pacienteId,
                    null, profissionalId, "Profissional " + profissionalId, null, null, null));
            return this;
        }

        @Override
        public ConsultaInfo consulta(Long id) {
            ConsultaInfo c = consultas.get(id);
            if (c == null) throw new RecursoNaoEncontradoException("Consulta " + id + " não encontrada.");
            return c;
        }

        @Override
        public List<ConsultaInfo> consultasDoDia(LocalDate data, Long profissionalId) {
            return List.of();
        }

        @Override
        public List<ContagemConsulta> contarNoPeriodo(LocalDate de, LocalDate ate) {
            return List.of();
        }

        @Override
        public void iniciarAtendimento(Long consultaId) {
            chamadas.add("iniciarAtendimento:" + consultaId);
        }

        @Override
        public void concluir(Long consultaId) {
            chamadas.add("concluir:" + consultaId);
        }
    }
}
