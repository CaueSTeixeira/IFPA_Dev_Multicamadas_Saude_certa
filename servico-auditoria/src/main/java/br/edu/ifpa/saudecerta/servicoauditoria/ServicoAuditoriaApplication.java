package br.edu.ifpa.saudecerta.servicoauditoria;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Servico de Auditoria do SaudeCerta (missao PF-1, ADR 0011).
 *
 * Era o modulo "auditoria" do monolito. Agora roda em processo proprio, com
 * banco proprio, e o monolito fala com ele por REST:
 *   POST /api/registros   recebe um registro da trilha
 *   GET  /api/registros   consulta os mais recentes (opcionalmente de um paciente)
 * Toda chamada exige o cabecalho X-Api-Key (chave compartilhada entre os servicos).
 */
@SpringBootApplication
public class ServicoAuditoriaApplication {

    public static void main(String[] args) {
        SpringApplication.run(ServicoAuditoriaApplication.class, args);
    }
}
