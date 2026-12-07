package br.edu.ifpa.saudecerta.prontuario.adaptador.persistencia;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import br.edu.ifpa.saudecerta.prontuario.dominio.Prescricao;
import jakarta.persistence.*;
@Entity
@Table(name = "prescricao", indexes = @Index(name = "idx_prescricao_atendimento", columnList = "atendimento_id"))
public class PrescricaoJpa {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "atendimento_id", nullable = false, updatable = false) private Long atendimentoId;
    @Column(nullable = false, updatable = false) private LocalDateTime dataEmissao;
    @ElementCollection
    @CollectionTable(name = "item_prescricao", joinColumns = @JoinColumn(name = "prescricao_id"))
    @OrderColumn(name = "ordem")
    private List<ItemJpa> itens = new ArrayList<>();
    protected PrescricaoJpa() {}
    @Embeddable
    public static class ItemJpa {
        @Column(nullable = false, length = 200) private String medicamento;
        @Column(nullable = false, length = 200) private String dose;
        @Column(nullable = false, length = 500) private String posologia;
        protected ItemJpa() {}
        ItemJpa(Prescricao.Item i) { medicamento = i.medicamento(); dose = i.dose(); posologia = i.posologia(); }
        Prescricao.Item paraDominio() { return new Prescricao.Item(medicamento, dose, posologia); }
    }
    static PrescricaoJpa de(Prescricao p) {
        PrescricaoJpa j = new PrescricaoJpa();
        j.atendimentoId = p.getAtendimentoId(); j.dataEmissao = p.getDataEmissao();
        p.getItens().forEach(i -> j.itens.add(new ItemJpa(i)));
        return j;
    }
    Prescricao paraDominio() { return Prescricao.reconstituir(id, atendimentoId, dataEmissao, itens.stream().map(ItemJpa::paraDominio).toList()); }
}
