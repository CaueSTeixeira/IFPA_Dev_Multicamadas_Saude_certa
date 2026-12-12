package br.edu.ifpa.componentes.cpf;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Liga a anotacao @CpfValido a regra de Cpf.valido. */
public class CpfValidoValidator implements ConstraintValidator<CpfValido, CharSequence> {

    @Override
    public boolean isValid(CharSequence valor, ConstraintValidatorContext contexto) {
        return valor == null || Cpf.valido(valor.toString());
    }
}
