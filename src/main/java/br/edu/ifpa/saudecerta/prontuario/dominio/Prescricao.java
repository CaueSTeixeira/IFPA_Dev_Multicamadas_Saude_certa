package br.edu.ifpa.saudecerta.prontuario.dominio;

import java.time.LocalDateTime;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import br.edu.ifpa.saudecerta.compartilhado.erro.RegraDeNegocioException;

/** Agregado de prescrição, sem dependências de infraestrutura. */
public class Prescricao {
    public record Item(String medicamento, String dose, String posologia) {}
    private final Long id;
    private final Long atendimentoId;
    private LocalDateTime dataEmissao;
    private final List<Item> itens = new ArrayList<>();

    public Prescricao(Long atendimentoId) { this(null, atendimentoId, null, List.of()); }
    private Prescricao(Long id, Long atendimentoId, LocalDateTime dataEmissao, List<Item> itens) {
        if (atendimentoId == null) throw new RegraDeNegocioException("Informe o atendimento.");
        this.id = id;
        this.atendimentoId = atendimentoId;
        this.dataEmissao = dataEmissao;
        this.itens.addAll(itens);
    }
    public static Prescricao reconstituir(Long id, Long atendimentoId, LocalDateTime dataEmissao, List<Item> itens) {
        return new Prescricao(id, atendimentoId, dataEmissao, itens);
    }
    public void adicionar(Item item, String alertasDoPaciente) {
        if (dataEmissao != null) throw new RegraDeNegocioException("Prescrição emitida não pode ser alterada.");
        if (item == null || vazio(item.medicamento()) || vazio(item.dose()) || vazio(item.posologia())) {
            throw new RegraDeNegocioException("Informe medicamento, dose e posologia de cada item.");
        }
        if (item.medicamento().length() > 200 || item.dose().length() > 200 || item.posologia().length() > 500)
            throw new RegraDeNegocioException("Limites: medicamento e dose até 200 caracteres; posologia até 500.");
        String principio = nomeMedicamento(item.medicamento());
        if (itens.stream().anyMatch(i -> nomeMedicamento(i.medicamento()).equals(principio))) {
            throw new RegraDeNegocioException("Medicamento repetido na prescrição.");
        }
        // Retira concentração a partir do primeiro número e compara palavras completas.
        String alertas = " " + normalizar(alertasDoPaciente) + " ";
        if (!principio.isBlank() && alertas.contains(" " + principio + " ")) {
            throw new RegraDeNegocioException("Medicamento recusado: consta nos alertas do paciente (possível alergia): " + item.medicamento());
        }
        itens.add(new Item(item.medicamento().trim(), item.dose().trim(), item.posologia().trim()));
    }
    private static String nomeMedicamento(String medicamento) {
        return normalizar(medicamento).replaceFirst("\\s+\\d.*$", "").trim();
    }
    private static boolean vazio(String s) { return s == null || s.isBlank(); }
    private static String normalizar(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }
    public void validarParaEmissao() {
        if (itens.isEmpty()) throw new RegraDeNegocioException("A prescrição deve ter pelo menos um medicamento.");
    }
    public void emitir(LocalDateTime agora) {
        if (dataEmissao != null) throw new RegraDeNegocioException("Prescrição já emitida.");
        validarParaEmissao();
        dataEmissao = java.util.Objects.requireNonNull(agora);
    }
    public Long getId() { return id; }
    public Long getAtendimentoId() { return atendimentoId; }
    public LocalDateTime getDataEmissao() { return dataEmissao; }
    public List<Item> getItens() { return List.copyOf(itens); }
}
