package ar.edu.uai.lia.lookiate.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class AiWakerTest {

    @Test
    void despiertaALaIaUnaSolaVezPorMinuto() throws Exception {
        CountDownLatch called = new CountDownLatch(1);
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/health", exchange -> {
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
            called.countDown();
        });
        server.start();
        try {
            AiWaker waker = new AiWaker("http://localhost:" + server.getAddress().getPort() + "/");
            assertThat(waker.wake()).isTrue();
            assertThat(waker.wake()).isFalse();
            assertThat(called.await(5, TimeUnit.SECONDS)).isTrue();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void siLaIaNoRespondeNoFalla() {
        assertThat(new AiWaker("http://localhost:1").wake()).isTrue();
    }
}
