package br.edu.ifpa.componentes.cpf;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.RECORD_COMPONENT;
import static java.lang.annotation.ElementType.TYPE_USE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * Bean Validation: o texto anotado precisa ser um CPF valido.
 * Nulo e considerado valido (combine com @NotBlank se for obrigatorio).
 *
 * Exige um provedor de Bean Validation (ex.: Hibernate Validator, ja incluso
 * no spring-boot-starter-validation).
 */
@Documented
@Constraint(validatedBy = CpfValidoValidator.class)
@Target({FIELD, PARAMETER, RECORD_COMPONENT, TYPE_USE})
@Retention(RUNTIME)
public @interface CpfValido {

    String message() default "CPF inválido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
