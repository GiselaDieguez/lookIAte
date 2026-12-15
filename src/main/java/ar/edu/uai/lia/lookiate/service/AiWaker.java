package ar.edu.uai.lia.lookiate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

/**
 * En el plan gratuito de Render el servicio de IA se duerme. Cuando alguien abre la app
 * se lo despierta en segundo plano, para que esté listo al cargar una prenda.
 */
@Component
public class AiWaker {

    private static final Logger log = LoggerFactory.getLogger(AiWaker.class);
    private static final long MIN_INTERVAL_NANOS = Duration.ofMinutes(1).toNanos();

    private final URI health;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final AtomicLong last = new AtomicLong(System.nanoTime() - MIN_INTERVAL_NANOS);

    public AiWaker(@Value("${ai.client.base-url}") String baseUrl) {
        this.health = URI.create(baseUrl.replaceAll("/+$", "") + "/health");
    }

    /** No espera la respuesta. Como mucho un aviso por minuto, aunque lo pidan muchas veces. */
    public boolean wake() {
        long now = System.nanoTime();
        long previous = last.get();
        if (now - previous < MIN_INTERVAL_NANOS || !last.compareAndSet(previous, now)) {
            return false;
        }
        http.sendAsync(HttpRequest.newBuilder(health).timeout(Duration.ofMinutes(4)).build(),
                        HttpResponse.BodyHandlers.discarding())
                .whenComplete((r, e) -> {
                    if (e != null) log.info("El servicio de IA todavía no responde: {}", e.getMessage());
                });
        return true;
    }
}
