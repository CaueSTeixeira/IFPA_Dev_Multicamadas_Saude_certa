package br.edu.ifpa.saudecerta.dubles;

import java.util.ArrayList;
import java.util.List;

import br.edu.ifpa.saudecerta.auditoria.api.Auditoria;
import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;

/** Duble da porta Auditoria (missao E3-6): guarda os eventos numa lista para o teste conferir. */
public class AuditoriaEmMemoria implements Auditoria {

    private final List<EventoDeAuditoria> eventos = new ArrayList<>();

    @Override
    public void registrar(EventoDeAuditoria evento) {
        eventos.add(evento);
    }

    public List<EventoDeAuditoria> eventos() {
        return eventos;
    }

    public List<String> acoes() {
        return eventos.stream().map(EventoDeAuditoria::acao).toList();
    }
}
