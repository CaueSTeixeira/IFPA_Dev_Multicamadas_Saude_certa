package br.edu.ifpa.saudecerta.servicoauditoria.persistencia;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.edu.ifpa.saudecerta.servicoauditoria.modelo.RegistroDeAuditoria;

/** Ordena pelo instante do fato: a ordem de chegada pode diferir (ADR 0010). */
public interface RegistroDeAuditoriaRepository extends JpaRepository<RegistroDeAuditoria, Long> {

    List<RegistroDeAuditoria> findTop200ByOrderByQuandoDescIdDesc();

    List<RegistroDeAuditoria> findTop200ByPacienteIdOrderByQuandoDescIdDesc(Long pacienteId);
}
