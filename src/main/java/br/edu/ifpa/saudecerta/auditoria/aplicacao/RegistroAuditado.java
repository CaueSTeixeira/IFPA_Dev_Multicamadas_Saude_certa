package br.edu.ifpa.saudecerta.auditoria.aplicacao;

import java.time.LocalDateTime;

/**
 * Um registro da trilha, como a tela de auditoria o recebe. E o mesmo formato
 * devolvido pelo Servico de Auditoria (GET /api/registros), por isso a tela
 * nao percebe se a trilha esta no monolito ou no servico.
 */
public record RegistroAuditado(Long id, LocalDateTime quando, String usuario, String perfil, String acao,
        String recurso, Long recursoId, Long pacienteId, String detalhe) {
}
