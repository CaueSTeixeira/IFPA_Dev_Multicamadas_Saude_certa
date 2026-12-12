package br.edu.ifpa.saudecerta.agenda.aplicacao;

import java.time.LocalDateTime;

/**
 * O que o paciente ve de uma consulta no portal (missao E3-4).
 *
 * De proposito NAO tem: identificador do paciente, alertas, observacao da
 * recepcao nem nada do prontuario (queixa, evolucao, conduta). O portal mostra
 * so dados de agendamento.
 */
public record ConsultaDoPortal(Long id, LocalDateTime inicio, int duracaoMinutos, String status, String profissional,
        String especialidade, String motivoCancelamento, boolean podeCancelar) {
}
