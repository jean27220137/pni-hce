package pe.edu.unsch.pnihce.gateway.usuarios;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.unsch.pnihce.gateway.client.AuditClient;
import reactor.test.StepVerifier;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * GW-RF-18: validación de rol del solicitante en el alta de usuarios.
 * Usa MockWebServer para simular RENIEC y CMP.
 */
class RegistroUsuarioServiceTest {

    private MockWebServer reniecServer;
    private MockWebServer cmpServer;
    private RegistroUsuarioService servicio;
    private AuditClient auditClient;

    @BeforeEach
    void setUp() throws IOException {
        reniecServer = new MockWebServer();
        cmpServer    = new MockWebServer();
        reniecServer.start();
        cmpServer.start();

        var identidad = new IdentidadService(
                WebClient.builder(),
                reniecServer.url("/").toString(),
                cmpServer.url("/").toString());
        // KeycloakAdminClient no llega a usarse en los tests de validación de rol
        var keycloak = mock(KeycloakAdminClient.class);
        auditClient = mock(AuditClient.class);
        servicio = new RegistroUsuarioService(identidad, keycloak, auditClient);
    }

    @AfterEach
    void tearDown() throws IOException {
        reniecServer.shutdown();
        cmpServer.shutdown();
    }

    // GW-RF-18: ADMIN_ESTABLECIMIENTO no puede crear ADMIN_ESTABLECIMIENTO
    @Test
    void registrar_adminEstabIntentaCrearAdmin_403() {
        var req = new RegistroUsuarioRequest("40000099", null,
                "nuevo@pnihce.pe", "ADMIN_ESTABLECIMIENTO", "POSTA0001", "pass1234");

        Jwt jwt = jwtAdminEstab("POSTA0001");

        StepVerifier.create(servicio.registrar(req, jwt, null))
                .expectErrorMatches(e -> e instanceof ResponseStatusException rse
                        && rse.getStatusCode() == HttpStatus.FORBIDDEN)
                .verify();
    }

    // GW-RF-18: ADMIN_ESTABLECIMIENTO no puede crear médico en otra clínica
    @Test
    void registrar_adminEstabOtroEstablecimiento_403() {
        reniecServer.enqueue(new MockResponse()
                .setBody("{\"dni\":\"40000099\",\"nombres\":\"Juan\",\"apellidos\":\"Test\",\"estado\":\"ACTIVO\"}")
                .addHeader("Content-Type", "application/json"));

        var req = new RegistroUsuarioRequest("40000099", null,
                "nuevo@pnihce.pe", "MEDICO", "CLINI0001", "pass1234");

        Jwt jwt = jwtAdminEstab("POSTA0001");

        StepVerifier.create(servicio.registrar(req, jwt, null))
                .expectErrorMatches(e -> e instanceof ResponseStatusException rse
                        && rse.getStatusCode() == HttpStatus.FORBIDDEN)
                .verify();
    }

    // GW-RF-18: ADMIN_PLATAFORMA no puede crear PACIENTE
    @Test
    void registrar_adminPlataformaRolInvalido_400() {
        var req = new RegistroUsuarioRequest("40000099", null,
                "nuevo@pnihce.pe", "PACIENTE", "POSTA0001", "pass1234");

        Jwt jwt = jwtAdminPlat();

        StepVerifier.create(servicio.registrar(req, jwt, null))
                .expectErrorMatches(e -> e instanceof ResponseStatusException rse
                        && rse.getStatusCode() == HttpStatus.BAD_REQUEST)
                .verify();
    }

    // GW-RF-18: DNI no existe en RENIEC → 422
    @Test
    void registrar_dniInexistente_422() {
        reniecServer.enqueue(new MockResponse().setResponseCode(404));

        var req = new RegistroUsuarioRequest("99999999", null,
                "nuevo@pnihce.pe", "MEDICO", "POSTA0001", "pass1234");

        Jwt jwt = jwtAdminEstab("POSTA0001");

        StepVerifier.create(servicio.registrar(req, jwt, null))
                .expectErrorMatches(e -> e instanceof ResponseStatusException rse
                        && rse.getStatusCode() == HttpStatus.UNPROCESSABLE_ENTITY)
                .verify();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private Jwt jwtAdminEstab(String estab) {
        return Jwt.withTokenValue("tok").header("alg", "RS256")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(3600))
                .subject("user-id-admin")
                .claim("preferred_username", "admin.posta")
                .claim("establecimiento", estab)
                .claim("realm_access", Map.of("roles", java.util.List.of("ADMIN_ESTABLECIMIENTO")))
                .build();
    }

    private Jwt jwtAdminPlat() {
        return Jwt.withTokenValue("tok").header("alg", "RS256")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(3600))
                .subject("user-id-plat")
                .claim("preferred_username", "admin")
                .claim("realm_access", Map.of("roles", java.util.List.of("ADMIN_PLATAFORMA")))
                .build();
    }
}
