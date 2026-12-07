package br.edu.ifpa.saudecerta.prontuario.adaptador.persistencia;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AtendimentoJpaRepository extends JpaRepository<AtendimentoJpa, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from AtendimentoJpa a where a.id = :id")
    Optional<AtendimentoJpa> buscarParaAlterar(@org.springframework.data.repository.query.Param("id") Long id);

    Optional<AtendimentoJpa> findByConsultaId(Long consultaId);

    List<AtendimentoJpa> findByPacienteIdOrderByInicioDesc(Long pacienteId);
}
