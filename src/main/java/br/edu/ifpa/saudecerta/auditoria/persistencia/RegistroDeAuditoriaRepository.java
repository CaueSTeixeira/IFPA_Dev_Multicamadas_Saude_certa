package br.edu.ifpa.saudecerta.auditoria.persistencia;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.edu.ifpa.saudecerta.auditoria.modelo.RegistroDeAuditoria;

/**
 * Ordena pelo instante do fato ("quando") e nao so pelo ID: na auditoria
 * assincrona a ordem de gravacao pode diferir da ordem dos acontecimentos.
 */
public interface RegistroDeAuditoriaRepository extends JpaRepository<RegistroDeAuditoria, Long> {

    List<RegistroDeAuditoria> findTop200ByOrderByQuandoDescIdDesc();

    List<RegistroDeAuditoria> findTop200ByPacienteIdOrderByQuandoDescIdDesc(Long pacienteId);
}
