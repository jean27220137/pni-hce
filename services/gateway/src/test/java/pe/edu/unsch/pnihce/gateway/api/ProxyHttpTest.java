package pe.edu.unsch.pnihce.gateway.api;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pe.edu.unsch.pnihce.commons.firma.VerificadorFirma;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProxyHttpTest {

    private static final MockWebServer DESTINO = new MockWebServer();
    private static final HttpClient CLIENTE = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1).build();

    @LocalServerPort int puerto;

    @MockitoBean JwtDecoder decoder;
    @MockitoBean VerificadorFirma verificador;

    @DynamicPropertySource
    static void servicios(DynamicPropertyRegistry registry) {
        for (String servicio : List.of("mpi", "consent", "audit")) {
            registry.add("app." + servicio + ".base-url", () -> DESTINO.url("/").toString().replaceFirst("/$", ""));
        }
    }

    @AfterAll
    static void apagarDestino() throws IOException {
        DESTINO.shutdown();
    }

    // GW-RF-13: cada conexión gestiona su propio framing HTTP.
    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/mpi/establecimientos", "/api/v1/consent/pacientes/71234567",
            "/api/v1/audit/estadisticas"})
    void reenviaRespuestaFragmentadaSinDuplicarElFraming(String ruta) throws Exception {
        var contenido = "{\"nombre\":\"Clínica de prueba\"}";
        DESTINO.enqueue(new MockResponse()
                .setHeader("Content-Type", "application/json")
                .setHeader("Cache-Control", "private, no-store")
                .setHeader("Connection", "X-Conexion-Local")
                .setHeader("X-Conexion-Local", "destino")
                .setChunkedBody(contenido, 5));

        var respuesta = CLIENTE.send(solicitud(ruta).GET().build(), HttpResponse.BodyHandlers.ofString());

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(respuesta.body()).isEqualTo(contenido);
        assertThat(respuesta.headers().firstValue("Content-Type")).contains("application/json");
        assertThat(respuesta.headers().allValues("Cache-Control")).anyMatch(v -> v.contains("private, no-store"));
        assertThat(respuesta.headers().allValues("Transfer-Encoding")).hasSizeLessThanOrEqualTo(1);
        assertThat(respuesta.headers().allValues("X-Conexion-Local")).isEmpty();
        assertThat(DESTINO.takeRequest().getHeader("Authorization")).isEqualTo("Bearer demo-http");
    }

    @Test
    void conservaEstadoYLocationDeUnAltaSinCuerpo() throws Exception {
        var ruta = "/api/v1/mpi/vinculos";
        var location = ruta + "/71234567";
        DESTINO.enqueue(new MockResponse().setResponseCode(201).setHeader("Location", location));

        var respuesta = CLIENTE.send(solicitud(ruta)
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString("{}")).build(), HttpResponse.BodyHandlers.ofString());

        assertThat(respuesta.statusCode()).isEqualTo(201);
        assertThat(respuesta.headers().firstValue("Location")).contains(location);
        assertThat(respuesta.body()).isEmpty();
        assertThat(DESTINO.takeRequest().getMethod()).isEqualTo("PUT");
    }

    private HttpRequest.Builder solicitud(String ruta) {
        when(decoder.decode("demo-http")).thenReturn(Jwt.withTokenValue("demo-http")
                .header("alg", "RS256")
                .claim("preferred_username", "medico-test")
                .claim("realm_access", Map.of("roles", List.of("MEDICO")))
                .build());
        return HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .header("Authorization", "Bearer demo-http");
    }
}
