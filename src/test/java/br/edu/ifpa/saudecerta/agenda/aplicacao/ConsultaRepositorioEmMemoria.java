package br.edu.ifpa.saudecerta.agenda.aplicacao;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import br.edu.ifpa.saudecerta.agenda.api.ContagemConsulta;
import br.edu.ifpa.saudecerta.agenda.dominio.Consulta;

/**
 * Adaptador de saida EM MEMORIA para a porta ConsultaRepositorio (missao E3-6).
 * E a prova pratica da arquitetura hexagonal: o AgendaService funciona com
 * qualquer implementacao da porta, sem Spring, JPA ou banco.
 */
public class ConsultaRepositorioEmMemoria implements ConsultaRepositorio {

    private final Map<Long, Consulta> consultas = new LinkedHashMap<>();
    private long proximoId = 1;

    @Override
    public Consulta salvar(Consulta consulta) {
        Consulta salva = consulta.getId() != null ? consulta
                : Consulta.reconstituir(proximoId++, consulta.getPacienteId(), consulta.getProfissionalId(),
                        consulta.getInicio(), consulta.getDuracaoMinutos(), consulta.getStatus(),
                        consulta.getObservacao(), consulta.getMotivoCancelamento());
        consultas.put(salva.getId(), salva);
        return salva;
    }

    @Override
    public Optional<Consulta> buscarPorId(Long id) {
        return Optional.ofNullable(consultas.get(id));
    }

    @Override
    public List<Consulta> doDia(LocalDate data) {
        return filtrar(c -> c.getInicio().toLocalDate().equals(data));
    }

    @Override
    public List<ContagemConsulta> contarNoPeriodo(LocalDate de, LocalDate ate) {
        Map<List<Object>, Long> grupos = consultas.values().stream()
                .filter(c -> !c.getInicio().toLocalDate().isBefore(de) && !c.getInicio().toLocalDate().isAfter(ate))
                .collect(Collectors.groupingBy(c -> List.of(c.getProfissionalId(), c.getStatus().name()),
                        Collectors.counting()));
        List<ContagemConsulta> lista = new ArrayList<>();
        grupos.forEach((chave, total) -> lista.add(new ContagemConsulta((Long) chave.get(0), (String) chave.get(1), total)));
        return lista;
    }

    @Override
    public List<Consulta> doProfissionalNoDia(Long profissionalId, LocalDate data) {
        return filtrar(c -> c.getProfissionalId().equals(profissionalId) && c.getInicio().toLocalDate().equals(data));
    }

    @Override
    public List<Consulta> doPacienteNoDia(Long pacienteId, LocalDate data) {
        return filtrar(c -> c.getPacienteId().equals(pacienteId) && c.getInicio().toLocalDate().equals(data));
    }

    @Override
    public List<Consulta> doPaciente(Long pacienteId) {
        return consultas.values().stream().filter(c -> c.getPacienteId().equals(pacienteId))
                .sorted(Comparator.comparing(Consulta::getInicio).reversed()).toList();
    }

    public int quantidade() {
        return consultas.size();
    }

    private List<Consulta> filtrar(Predicate<Consulta> condicao) {
        return consultas.values().stream().filter(condicao).sorted(Comparator.comparing(Consulta::getInicio)).toList();
    }
}
