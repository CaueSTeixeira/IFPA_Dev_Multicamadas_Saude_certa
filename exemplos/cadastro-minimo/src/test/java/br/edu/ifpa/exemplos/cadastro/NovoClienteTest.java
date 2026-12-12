package br.edu.ifpa.exemplos.cadastro;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/** O componente funciona fora do SaudeCerta, com Bean Validation puro. */
class NovoClienteTest {

    private static ValidatorFactory fabrica;
    private static Validator validador;

    @BeforeAll
    static void criar() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validador = fabrica.getValidator();
    }

    @AfterAll
    static void fechar() {
        fabrica.close();
    }

    @Test
    void aceitaCpfValido() {
        assertThat(validador.validate(new NovoCliente("Maria", "158.813.998-03"))).isEmpty();
    }

    @Test
    void recusaCpfInvalidoComAMensagemDoComponente() {
        assertThat(validador.validate(new NovoCliente("Maria", "111.111.111-11")))
                .extracting(v -> v.getMessage())
                .containsExactly("CPF inválido");
    }

    @Test
    void cpfEmBrancoCaiNoNotBlankENaoNoComponente() {
        assertThat(validador.validate(new NovoCliente("Maria", " ")))
                .extracting(v -> v.getMessage())
                .contains("Informe o CPF");
    }
}
