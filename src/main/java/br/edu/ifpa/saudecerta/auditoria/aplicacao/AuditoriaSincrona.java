package br.edu.ifpa.saudecerta.auditoria.aplicacao;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import br.edu.ifpa.saudecerta.auditoria.api.Auditoria;
import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;

/**
 * Modo SINCRONO (ADR 0003, substituida pela ADR 0010): a operacao so responde
 * depois que o registro foi gravado. Mantido para comparacao com o Raio-X e
 * como alternativa de configuracao: saudecerta.auditoria.modo=sincrona
 */
@Service
@ConditionalOnProperty(name = "saudecerta.auditoria.modo", havingValue = "sincrona")
public class AuditoriaSincrona implements Auditoria {

    private final AuditoriaService gravador;
    private final Clock relogio;

    public AuditoriaSincrona(AuditoriaService gravador, Clock relogio) {
        this.gravador = gravador;
        this.relogio = relogio;
    }

    @Override
    public void registrar(EventoDeAuditoria evento) {
        gravador.gravar(new AuditoriaSolicitada(evento, LocalDateTime.now(relogio)));
    }
}
