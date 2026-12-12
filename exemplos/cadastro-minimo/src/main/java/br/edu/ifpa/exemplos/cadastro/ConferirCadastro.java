package br.edu.ifpa.exemplos.cadastro;

import java.util.Set;

import br.edu.ifpa.componentes.cpf.Cpf;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * Programa de linha de comando que usa o componente de duas formas:
 * chamando Cpf diretamente e pela anotacao @CpfValido (Bean Validation).
 *
 *   mvn -q compile exec:java "-Dexec.args=Maria 158.813.998-03"
 */
public final class ConferirCadastro {

    private ConferirCadastro() {
    }

    public static void main(String[] args) {
        String nome = args.length > 0 ? args[0] : "";
        String cpf = args.length > 1 ? args[1] : "";

        System.out.println("CPF informado: " + Cpf.formatar(cpf) + " -> " + (Cpf.valido(cpf) ? "válido" : "inválido"));

        try (ValidatorFactory fabrica = Validation.buildDefaultValidatorFactory()) {
            Validator validador = fabrica.getValidator();
            Set<ConstraintViolation<NovoCliente>> erros = validador.validate(new NovoCliente(nome, cpf));
            if (erros.isEmpty()) {
                System.out.println("Cadastro aceito.");
            } else {
                erros.forEach(e -> System.out.println("Recusado: " + e.getPropertyPath() + " - " + e.getMessage()));
            }
        }
    }
}
