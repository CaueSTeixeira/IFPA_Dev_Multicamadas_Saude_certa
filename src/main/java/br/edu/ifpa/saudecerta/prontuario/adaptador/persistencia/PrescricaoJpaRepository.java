package br.edu.ifpa.saudecerta.prontuario.adaptador.persistencia;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
public interface PrescricaoJpaRepository extends JpaRepository<PrescricaoJpa, Long> {
    @EntityGraph(attributePaths = "itens")
    List<PrescricaoJpa> findByAtendimentoIdOrderByDataEmissaoAscIdAsc(Long atendimentoId);
}
