package br.edu.ifpa.saudecerta.agenda.adaptador.persistencia;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.edu.ifpa.saudecerta.agenda.dominio.StatusConsulta;

public interface ConsultaJpaRepository extends JpaRepository<ConsultaJpa, Long> {

    interface Contagem {
        Long getProfissionalId();
        StatusConsulta getStatus();
        Long getTotal();
    }

    @Query("""
            select c.profissionalId as profissionalId, c.status as status, count(c) as total
            from ConsultaJpa c
            where c.inicio >= :de and c.inicio < :fimExclusivo
            group by c.profissionalId, c.status
            """)
    List<Contagem> contarNoPeriodo(@Param("de") LocalDateTime de,
            @Param("fimExclusivo") LocalDateTime fimExclusivo);

    List<ConsultaJpa> findByInicioBetweenOrderByInicio(LocalDateTime de, LocalDateTime ate);

    List<ConsultaJpa> findByProfissionalIdAndInicioBetweenOrderByInicio(Long profissionalId, LocalDateTime de,
            LocalDateTime ate);

    List<ConsultaJpa> findByPacienteIdOrderByInicioDesc(Long pacienteId);

    List<ConsultaJpa> findByPacienteIdAndInicioBetweenOrderByInicio(Long pacienteId, LocalDateTime de,
            LocalDateTime ate);
}
