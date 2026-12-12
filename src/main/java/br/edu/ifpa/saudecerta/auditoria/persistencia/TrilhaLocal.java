package br.edu.ifpa.saudecerta.auditoria.persistencia;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.AuditoriaSolicitada;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.RegistroAuditado;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.TrilhaDeAuditoria;
import br.edu.ifpa.saudecerta.auditoria.modelo.RegistroDeAuditoria;

/**
 * Trilha no banco do proprio monolito (destino "local", o padrao): o SaudeCerta
 * continua subindo com um unico comando, sem depender do servico externo.
 *
 * REQUIRES_NEW: o registro e gravado em transacao propria. Se a operacao de
 * negocio falhar e sofrer rollback, a trilha permanece - tentativas tambem
 * interessam (ADR 0003 e 0010).
 */
@Component
@ConditionalOnProperty(name = "saudecerta.auditoria.destino", havingValue = "local", matchIfMissing = true)
public class TrilhaLocal implements TrilhaDeAuditoria {

    private final RegistroDeAuditoriaRepository registros;

    public TrilhaLocal(RegistroDeAuditoriaRepository registros) {
        this.registros = registros;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void gravar(AuditoriaSolicitada solicitacao) {
        EventoDeAuditoria evento = solicitacao.evento();
        registros.save(new RegistroDeAuditoria(solicitacao.quando(), limitar(evento.usuario(), 60),
                evento.perfil(), evento.acao(), evento.recurso(), evento.recursoId(), evento.pacienteId(),
                limitar(evento.detalhe(), 300)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RegistroAuditado> recentes(Long pacienteId) {
        List<RegistroDeAuditoria> lista = pacienteId == null
                ? registros.findTop200ByOrderByQuandoDescIdDesc()
                : registros.findTop200ByPacienteIdOrderByQuandoDescIdDesc(pacienteId);
        return lista.stream()
                .map(r -> new RegistroAuditado(r.getId(), r.getQuando(), r.getUsuario(), r.getPerfil(), r.getAcao(),
                        r.getRecurso(), r.getRecursoId(), r.getPacienteId(), r.getDetalhe()))
                .toList();
    }

    private static String limitar(String texto, int tamanho) {
        return texto == null || texto.length() <= tamanho ? texto : texto.substring(0, tamanho);
    }
}
