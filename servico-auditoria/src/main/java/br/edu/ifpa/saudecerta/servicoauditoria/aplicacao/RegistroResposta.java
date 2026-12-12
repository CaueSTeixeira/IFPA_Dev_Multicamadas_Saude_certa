package br.edu.ifpa.saudecerta.servicoauditoria.aplicacao;

import java.time.LocalDateTime;

import br.edu.ifpa.saudecerta.servicoauditoria.modelo.RegistroDeAuditoria;

/** Contrato de saida (GET /api/registros): mesmo formato que a tela de auditoria ja usava. */
public record RegistroResposta(Long id, LocalDateTime quando, String usuario, String perfil, String acao,
        String recurso, Long recursoId, Long pacienteId, String detalhe) {

    static RegistroResposta de(RegistroDeAuditoria r) {
        return new RegistroResposta(r.getId(), r.getQuando(), r.getUsuario(), r.getPerfil(), r.getAcao(),
                r.getRecurso(), r.getRecursoId(), r.getPacienteId(), r.getDetalhe());
    }
}
