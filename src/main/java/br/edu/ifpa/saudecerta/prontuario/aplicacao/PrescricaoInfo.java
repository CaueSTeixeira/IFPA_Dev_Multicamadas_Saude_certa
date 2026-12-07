package br.edu.ifpa.saudecerta.prontuario.aplicacao;
import java.time.LocalDateTime;
import java.util.List;
import br.edu.ifpa.saudecerta.prontuario.dominio.Prescricao;
public record PrescricaoInfo(Long id, Long atendimentoId, LocalDateTime dataEmissao, List<Prescricao.Item> itens) {
    static PrescricaoInfo de(Prescricao p) {
        return new PrescricaoInfo(p.getId(), p.getAtendimentoId(), p.getDataEmissao(), p.getItens());
    }
}
