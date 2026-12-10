package pe.edu.unsch.pnihce.gateway.client;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;
import pe.edu.unsch.pnihce.gateway.exception.ServicioNoDisponibleException;
import reactor.test.StepVerifier;

import java.io.IOException;

class ConsentClientTest {

    private MockWebServer server;
    private ConsentClient client;

    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        String baseUrl = "http://localhost:" + server.getPort();
        client = new ConsentClient(WebClient.create(), baseUrl);
    }

    @AfterEach
    void tearDown() throws IOException {
        server.shutdown();
    }

    // GW-RF-02: 200 + GRANTED → true
    @Test
    void tieneConsentimiento_granted_devuelveTrue() {
        server.enqueue(new MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody("{\"estado\":\"GRANTED\",\"actualizadoEn\":\"2026-11-01T00:00:00Z\"}"));

        StepVerifier.create(client.tieneConsentimiento("71234567"))
            .expectNext(true)
            .verifyComplete();
    }

    // GW-RF-02: 200 + REVOKED → false (→ 403 en el gateway)
    @Test
    void tieneConsentimiento_revoked_devuelveFalse() {
        server.enqueue(new MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody("{\"estado\":\"REVOKED\",\"actualizadoEn\":\"2026-11-01T00:00:00Z\"}"));

        StepVerifier.create(client.tieneConsentimiento("71234567"))
            .expectNext(false)
            .verifyComplete();
    }

    // GW-RF-02: 404 (no registrado) → false (→ 403 en el gateway)
    @Test
    void tieneConsentimiento_404_sinRegistro_devuelveFalse() {
        server.enqueue(new MockResponse().setResponseCode(404));

        StepVerifier.create(client.tieneConsentimiento("71234567"))
            .expectNext(false)
            .verifyComplete();
    }

    // GW-RF-02: 500 → ServicioNoDisponibleException (→ 503 en el gateway)
    @Test
    void tieneConsentimiento_500_lanzaServicioNoDisponible() {
        server.enqueue(new MockResponse().setResponseCode(500));

        StepVerifier.create(client.tieneConsentimiento("71234567"))
            .expectError(ServicioNoDisponibleException.class)
            .verify();
    }
}
