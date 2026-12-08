package br.edu.ifpa.saudecerta.painel.dominio;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Consolida contagens da agenda sem depender de Spring ou JPA. */
public record RelatorioConsultas(LocalDate de, LocalDate ate, long total,
        Map<String, Long> porSituacao, List<PorProfissional> porProfissional,
        List<PorEspecialidade> porEspecialidade) {

    public record Parcela(Long profissionalId, String profissional, String especialidade,
            String situacao, long quantidade) {}
    public record PorProfissional(Long profissionalId, String profissional, long total) {}
    public record PorEspecialidade(String especialidade, long total) {}

    private static final List<String> SITUACOES = List.of("AGENDADA", "CONFIRMADA", "EM_ATENDIMENTO",
            "REALIZADA", "CANCELADA");

    public static RelatorioConsultas consolidar(PeriodoRelatorio periodo, List<Parcela> parcelas) {
        Map<String, Long> situacoes = new LinkedHashMap<>();
        SITUACOES.forEach(s -> situacoes.put(s, 0L));
        Map<Long, PorProfissional> profissionais = new LinkedHashMap<>();
        Map<String, Long> especialidades = new TreeMap<>();
        long total = 0;
        for (Parcela p : parcelas) {
            total += p.quantidade();
            situacoes.merge(p.situacao(), p.quantidade(), Long::sum);
            profissionais.merge(p.profissionalId(),
                    new PorProfissional(p.profissionalId(), p.profissional(), p.quantidade()),
                    (a, b) -> new PorProfissional(a.profissionalId(), a.profissional(), a.total() + b.total()));
            especialidades.merge(p.especialidade(), p.quantidade(), Long::sum);
        }
        return new RelatorioConsultas(periodo.de(), periodo.ate(), total,
                java.util.Collections.unmodifiableMap(situacoes),
                profissionais.values().stream().sorted(Comparator.comparing(PorProfissional::profissional)
                        .thenComparing(PorProfissional::profissionalId)).toList(),
                especialidades.entrySet().stream().map(e -> new PorEspecialidade(e.getKey(), e.getValue())).toList());
    }
}
