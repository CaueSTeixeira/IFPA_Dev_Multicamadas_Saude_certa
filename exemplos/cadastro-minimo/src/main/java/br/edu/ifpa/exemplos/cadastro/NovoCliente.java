package br.edu.ifpa.exemplos.cadastro;

import br.edu.ifpa.componentes.cpf.CpfValido;
import jakarta.validation.constraints.NotBlank;

/** Cadastro de cliente de uma loja qualquer: nada a ver com clinica. */
public record NovoCliente(@NotBlank(message = "Informe o nome") String nome,
        @NotBlank(message = "Informe o CPF") @CpfValido String cpf) {
}
