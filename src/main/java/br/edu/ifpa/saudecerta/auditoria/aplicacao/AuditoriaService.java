package br.edu.ifpa.saudecerta.auditoria.aplicacao;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;
import br.edu.ifpa.saudecerta.auditoria.modelo.RegistroDeAuditoria;
import br.edu.ifpa.saudecerta.auditoria.persistencia.RegistroDeAuditoriaRepository;

/**
 * Grava e consulta a trilha de auditoria.
 *
 * QUEM chama a gravacao depende do modo (ADR 0010): na auditoria sincrona e a
 * propria requisicao (AuditoriaSincrona); na assincrona e uma thread da
 * auditoria (OuvinteDeAuditoria). A gravacao em si e a mesma nos dois modos.
 *
 * REQUIRES_NEW: o registro e gravado em transacao propria. Se a operacao de
 * negocio falhar e sofrer rollback, a trilha permanece - tentativas tambem
 * interessam.
 */
@Service
public class AuditoriaService {

    private final RegistroDeAuditoriaRepository registros;

    public AuditoriaService(RegistroDeAuditoriaRepository registros) {
        this.registros = registros;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void gravar(AuditoriaSolicitada solicitacao) {
        EventoDeAuditoria evento = solicitacao.evento();
        registros.save(new RegistroDeAuditoria(solicitacao.quando(), limitar(evento.usuario(), 60),
                evento.perfil(), evento.acao(), evento.recurso(), evento.recursoId(), evento.pacienteId(),
                limitar(evento.detalhe(), 300)));
    }

    @Transactional(readOnly = true)
    public List<RegistroDeAuditoria> recentes(Long pacienteId) {
        return pacienteId == null
                ? registros.findTop200ByOrderByQuandoDescIdDesc()
                : registros.findTop200ByPacienteIdOrderByQuandoDescIdDesc(pacienteId);
    }

    private static String limitar(String texto, int tamanho) {
        return texto == null || texto.length() <= tamanho ? texto : texto.substring(0, tamanho);
    }
}
