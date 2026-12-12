package br.edu.ifpa.saudecerta.auditoria.aplicacao;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import br.edu.ifpa.saudecerta.auditoria.api.Auditoria;
import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;

/**
 * Modo ASSINCRONO (padrao, ADR 0010): a operacao apenas PUBLICA um evento e
 * segue em frente. Quem grava e o OuvinteDeAuditoria, em outra thread.
 *
 * Os modulos continuam chamando a mesma interface Auditoria: nenhum deles
 * precisou mudar para a auditoria deixar de ser sincrona. E a injecao de
 * dependencias que permite trocar a implementacao por configuracao.
 */
@Service
@ConditionalOnProperty(name = "saudecerta.auditoria.modo", havingValue = "assincrona", matchIfMissing = true)
public class AuditoriaAssincrona implements Auditoria {

    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    public AuditoriaAssincrona(ApplicationEventPublisher eventos, Clock relogio) {
        this.eventos = eventos;
        this.relogio = relogio;
    }

    @Override
    public void registrar(EventoDeAuditoria evento) {
        eventos.publishEvent(new AuditoriaSolicitada(evento, LocalDateTime.now(relogio)));
    }
}
