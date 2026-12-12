package br.edu.ifpa.saudecerta.auditoria.aplicacao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;

/**
 * Consome os eventos de auditoria FORA do caminho da requisicao (ADR 0010).
 *
 * Por que @EventListener e nao @TransactionalEventListener(AFTER_COMMIT)?
 * Porque tentativas que terminam em rollback (ex.: PRESCRICAO_NEGADA) tambem
 * precisam ficar na trilha, como ja acontecia na auditoria sincrona.
 *
 * Se a gravacao falhar, tenta de novo (3 tentativas no total). Se ainda assim
 * falhar, o evento completo vai para o log "saudecerta.auditoria.nao-gravada",
 * para nao se perder sem deixar rastro.
 */
@Component
@ConditionalOnProperty(name = "saudecerta.auditoria.modo", havingValue = "assincrona", matchIfMissing = true)
public class OuvinteDeAuditoria {

    static final int TENTATIVAS = 3;

    private static final Logger NAO_GRAVADA = LoggerFactory.getLogger("saudecerta.auditoria.nao-gravada");
    private static final Logger LOG = LoggerFactory.getLogger(OuvinteDeAuditoria.class);

    private final AuditoriaService gravador;
    private final long pausaEntreTentativasMs;

    public OuvinteDeAuditoria(AuditoriaService gravador,
            @Value("${saudecerta.auditoria.pausa-entre-tentativas-ms:200}") long pausaEntreTentativasMs) {
        this.gravador = gravador;
        this.pausaEntreTentativasMs = pausaEntreTentativasMs;
    }

    @Async("executorDaAuditoria")
    @EventListener
    public void aoSolicitar(AuditoriaSolicitada solicitacao) {
        processar(solicitacao);
    }

    /** @return true se o registro foi gravado; false se foi parar no log de falhas. */
    boolean processar(AuditoriaSolicitada solicitacao) {
        for (int tentativa = 1; tentativa <= TENTATIVAS; tentativa++) {
            try {
                gravador.gravar(solicitacao);
                return true;
            } catch (RuntimeException erro) {
                LOG.warn("Falha ao gravar auditoria (tentativa {} de {}): {}", tentativa, TENTATIVAS,
                        erro.getMessage());
                if (tentativa < TENTATIVAS && !esperar(tentativa)) {
                    break;
                }
            }
        }
        EventoDeAuditoria e = solicitacao.evento();
        NAO_GRAVADA.error("AUDITORIA NAO GRAVADA apos {} tentativas: quando={} usuario={} perfil={} acao={} "
                + "recurso={} recursoId={} pacienteId={} detalhe={}", TENTATIVAS, solicitacao.quando(),
                e.usuario(), e.perfil(), e.acao(), e.recurso(), e.recursoId(), e.pacienteId(), e.detalhe());
        return false;
    }

    /** Espera um pouco mais a cada tentativa. Devolve false se a thread foi interrompida. */
    private boolean esperar(int tentativa) {
        if (pausaEntreTentativasMs <= 0) {
            return true;
        }
        try {
            Thread.sleep(pausaEntreTentativasMs * tentativa);
            return true;
        } catch (InterruptedException interrompida) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
