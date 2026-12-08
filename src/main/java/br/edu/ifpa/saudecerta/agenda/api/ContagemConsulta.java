package br.edu.ifpa.saudecerta.agenda.api;

/** Projecao de leitura: somente dados agregados, sem identificadores de pacientes. */
public record ContagemConsulta(Long profissionalId, String status, long total) {
}
