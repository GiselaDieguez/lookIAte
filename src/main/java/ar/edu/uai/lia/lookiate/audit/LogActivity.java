package ar.edu.uai.lia.lookiate.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca un endpoint cuya ejecución exitosa queda en la bitácora.
 * La registra {@link BitacoraInterceptor} al terminar el request (solo si respondió 2xx).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface LogActivity {
    Activity value();
}
