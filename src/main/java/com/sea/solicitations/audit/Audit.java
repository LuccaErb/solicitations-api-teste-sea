package com.sea.solicitations.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um método de serviço como ação crítica auditável.
 *
 * <pre>
 * &#64;Audit(action = "SOLICITATION_SUBMIT", targetType = "SOLICITATION", targetId = "#id")
 * </pre>
 *
 * {@code targetId} é uma expressão SpEL avaliada sobre os parâmetros do método
 * (por nome) e sobre {@code #result} (o retorno, nulo em caso de falha).
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit {

    String action();

    String targetType() default "";

    String targetId() default "";
}
