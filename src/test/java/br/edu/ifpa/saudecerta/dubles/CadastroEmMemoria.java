package br.edu.ifpa.saudecerta.dubles;

import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import br.edu.ifpa.saudecerta.cadastro.api.CadastroFachada;
import br.edu.ifpa.saudecerta.cadastro.api.PacienteResumo;
import br.edu.ifpa.saudecerta.cadastro.api.ProfissionalResumo;

/** Duble da CadastroFachada (missao E3-6): pacientes e profissionais montados pelo proprio teste. */
public class CadastroEmMemoria implements CadastroFachada {

    private final Map<Long, PacienteResumo> pacientes = new LinkedHashMap<>();
    private final Map<Long, ProfissionalResumo> profissionais = new LinkedHashMap<>();

    public CadastroEmMemoria comPaciente(long id, String nome, String alertas, boolean ativo) {
        pacientes.put(id, new PacienteResumo(id, nome, "15881399803", LocalDate.of(1990, 1, 1), alertas, ativo));
        return this;
    }

    public CadastroEmMemoria comProfissional(long id, String nome, String especialidade, boolean ativo) {
        profissionais.put(id, new ProfissionalResumo(id, nome, "CRM-" + id, especialidade, ativo));
        return this;
    }

    @Override
    public Optional<PacienteResumo> paciente(Long id) {
        return Optional.ofNullable(pacientes.get(id));
    }

    @Override
    public Map<Long, PacienteResumo> pacientes(Collection<Long> ids) {
        return ids.stream().filter(pacientes::containsKey).collect(Collectors.toMap(Function.identity(), pacientes::get));
    }

    @Override
    public Optional<ProfissionalResumo> profissional(Long id) {
        return Optional.ofNullable(profissionais.get(id));
    }

    @Override
    public Map<Long, ProfissionalResumo> profissionais(Collection<Long> ids) {
        return ids.stream().filter(profissionais::containsKey)
                .collect(Collectors.toMap(Function.identity(), profissionais::get));
    }

    @Override
    public List<ProfissionalResumo> profissionaisAtivos() {
        return profissionais.values().stream().filter(ProfissionalResumo::ativo).toList();
    }

    @Override
    public long totalDePacientesAtivos() {
        return pacientes.values().stream().filter(PacienteResumo::ativo).count();
    }
}
