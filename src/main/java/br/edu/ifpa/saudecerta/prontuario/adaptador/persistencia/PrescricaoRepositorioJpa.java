package br.edu.ifpa.saudecerta.prontuario.adaptador.persistencia;
import java.util.List;
import org.springframework.stereotype.Component;
import br.edu.ifpa.saudecerta.prontuario.aplicacao.PrescricaoRepositorio;
import br.edu.ifpa.saudecerta.prontuario.dominio.Prescricao;
@Component
public class PrescricaoRepositorioJpa implements PrescricaoRepositorio {
    private final PrescricaoJpaRepository jpa;
    public PrescricaoRepositorioJpa(PrescricaoJpaRepository jpa) { this.jpa = jpa; }
    @Override public Prescricao salvar(Prescricao p) {
        if (p.getId() != null || p.getDataEmissao() == null) throw new IllegalArgumentException("Somente novas prescrições emitidas.");
        return jpa.save(PrescricaoJpa.de(p)).paraDominio();
    }
    @Override public List<Prescricao> doAtendimento(Long id) {
        return jpa.findByAtendimentoIdOrderByDataEmissaoAscIdAsc(id).stream().map(PrescricaoJpa::paraDominio).toList();
    }
}
