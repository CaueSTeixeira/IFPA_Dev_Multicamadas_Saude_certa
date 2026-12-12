package br.edu.ifpa.saudecerta.auditoria.web;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.edu.ifpa.saudecerta.auditoria.aplicacao.RegistroAuditado;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.TrilhaDeAuditoria;

/**
 * Consulta da trilha para o ADMIN (a regra de acesso esta no SecurityConfig).
 * Com o destino remoto (ADR 0011), o monolito repassa a consulta ao Servico
 * de Auditoria; o navegador nunca fala direto com ele.
 */
@RestController
@RequestMapping("/api/auditoria")
public class AuditoriaController {

    private final TrilhaDeAuditoria trilha;

    public AuditoriaController(TrilhaDeAuditoria trilha) {
        this.trilha = trilha;
    }

    /** Ultimos 200 registros; com pacienteId, apenas os que tocam aquele paciente. */
    @GetMapping
    public List<RegistroAuditado> listar(@RequestParam(required = false) Long pacienteId) {
        return trilha.recentes(pacienteId);
    }
}
