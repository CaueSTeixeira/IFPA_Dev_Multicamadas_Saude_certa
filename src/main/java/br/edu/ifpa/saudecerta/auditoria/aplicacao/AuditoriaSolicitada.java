package br.edu.ifpa.saudecerta.auditoria.aplicacao;

import java.time.LocalDateTime;

import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;

/**
 * Evento interno do modulo de auditoria: "registre isto".
 *
 * O instante e carimbado no momento em que a operacao pede o registro, e nao
 * quando a gravacao acontece. Na auditoria assincrona os dois podem diferir
 * (fila, novas tentativas), e o que interessa a trilha e quando o fato ocorreu.
 */
public record AuditoriaSolicitada(EventoDeAuditoria evento, LocalDateTime quando) {
}
