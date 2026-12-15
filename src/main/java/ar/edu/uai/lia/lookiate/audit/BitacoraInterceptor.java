package ar.edu.uai.lia.lookiate.audit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeMap;

/**
 * Registra en la bitácora cada endpoint marcado con {@link LogActivity} que terminó bien (2xx).
 * El detalle lleva los ids de la URL y los parámetros (nunca el cuerpo, que puede tener
 * contraseñas o fotos).
 */
@Component
public class BitacoraInterceptor implements HandlerInterceptor {

    /** Parámetros que no aportan al detalle (el usuario ya queda registrado aparte). */
    private static final Set<String> SKIPPED_PARAMS = Set.of("userId");

    private final BitacoraService bitacora;

    public BitacoraInterceptor(BitacoraService bitacora) {
        this.bitacora = bitacora;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception ex) {
        if (ex != null || response.getStatus() >= 400 || !(handler instanceof HandlerMethod method)) {
            return;
        }
        LogActivity annotation = method.getMethodAnnotation(LogActivity.class);
        if (annotation != null) {
            bitacora.record(annotation.value(), detail(request));
        }
    }

    @SuppressWarnings("unchecked")
    private static String detail(HttpServletRequest request) {
        Map<String, String> values = new TreeMap<>();
        Object vars = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (vars instanceof Map<?, ?> map) {
            ((Map<String, String>) map).forEach(values::put);
        }
        request.getParameterMap().forEach((name, v) -> {
            if (!SKIPPED_PARAMS.contains(name) && v.length > 0) {
                values.put(name, v[0]);
            }
        });
        StringJoiner joiner = new StringJoiner(", ");
        values.forEach((k, v) -> joiner.add(k + "=" + v));
        return joiner.length() == 0 ? null : joiner.toString();
    }
}
