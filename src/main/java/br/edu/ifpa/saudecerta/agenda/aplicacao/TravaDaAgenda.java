package br.edu.ifpa.saudecerta.agenda.aplicacao;

/**
 * PORTA DE SAIDA (missao E3-5, ADR 0013): impede que duas transacoes
 * verifiquem o conflito de horario da mesma agenda ao mesmo tempo.
 *
 * Deve ser chamada DENTRO da transacao do caso de uso, antes de consultar
 * os horarios ocupados. A trava vale ate o fim da transacao (commit ou
 * rollback), ou seja, ate a consulta nova estar gravada.
 */
@FunctionalInterface
public interface TravaDaAgenda {

    /** Trava a agenda do profissional e a do paciente, sempre na mesma ordem. */
    void travar(Long profissionalId, Long pacienteId);
}
