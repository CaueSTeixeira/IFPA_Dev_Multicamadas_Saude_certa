package br.edu.ifpa.saudecerta.servicoauditoria.aplicacao;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Contrato de entrada do servico (corpo do POST /api/registros).
 * "quando" vem de quem registra: e o instante do fato, nao o da chegada.
 */
public record NovoRegistro(
        @NotNull(message = "Informe quando o fato ocorreu") LocalDateTime quando,
        String usuario,
        @Size(max = 20) String perfil,
        @NotBlank(message = "Informe a ação") @Size(max = 40) String acao,
        @Size(max = 40) String recurso,
        Long recursoId,
        Long pacienteId,
        String detalhe) {
}
