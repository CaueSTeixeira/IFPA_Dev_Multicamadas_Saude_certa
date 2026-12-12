package br.edu.ifpa.saudecerta.auditoria.aplicacao;

import java.util.List;

/**
 * PORTA DE SAIDA: onde a trilha de auditoria fica guardada (ADR 0011).
 *
 * Duas implementacoes, escolhidas por configuracao (saudecerta.auditoria.destino):
 *   local   -> TrilhaLocal: tabela no banco do proprio monolito (padrao, um processo so);
 *   remoto  -> TrilhaRemota: o Servico de Auditoria, outro processo com banco proprio, via REST.
 * Quem usa a porta (o ouvinte assincrono, o modo sincrono e a tela de
 * auditoria) nao sabe qual das duas esta em uso.
 */
public interface TrilhaDeAuditoria {

    /** Grava um registro. Pode lancar excecao: quem chama decide se tenta de novo. */
    void gravar(AuditoriaSolicitada solicitacao);

    /** Ultimos 200 registros, do mais recente para o mais antigo; com pacienteId, so os dele. */
    List<RegistroAuditado> recentes(Long pacienteId);
}
