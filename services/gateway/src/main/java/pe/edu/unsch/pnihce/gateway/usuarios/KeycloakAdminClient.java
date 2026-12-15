package pe.edu.unsch.pnihce.gateway.usuarios;

import io.netty.channel.ChannelOption;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cliente mínimo de la Admin REST API de Keycloak (crear usuario + asignar rol).
 * Usa el client service-account {@code pnihce-admin-api} declarado en el realm.
 */
@Component
public class KeycloakAdminClient {

    private final WebClient tokenClient;
    private final WebClient adminClient;
    private final String clientId;
    private final String clientSecret;
    private final String realm;

    public KeycloakAdminClient(
            WebClient.Builder builder,
            @Value("${keycloak.base-url:http://localhost:8180}") String baseUrl,
            @Value("${keycloak.realm:pni-hce}") String realm,
            @Value("${keycloak.admin-client.id:pnihce-admin-api}") String clientId,
            @Value("${keycloak.admin-client.secret:admin-api-secret-dev}") String clientSecret) {
        // Use a plain WebClient (no ServletBearerExchangeFilterFunction) so the
        // manually-set admin token is not overridden by the caller's Bearer token.
        WebClient.Builder plain = WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(
                        HttpClient.create()
                                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 2000)
                                .responseTimeout(Duration.ofSeconds(10))))
                .codecs(c -> c.defaultCodecs().maxInMemorySize(2 * 1024 * 1024));
        this.tokenClient = plain.baseUrl(baseUrl).build();
        this.adminClient = plain.baseUrl(baseUrl).build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.realm = realm;
    }

    /** Obtiene un access token para la Admin API mediante client_credentials. */
    public Mono<String> obtenerTokenAdmin() {
        return tokenClient.post()
                .uri("/realms/{realm}/protocol/openid-connect/token", realm)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData("grant_type", "client_credentials")
                        .with("client_id", clientId)
                        .with("client_secret", clientSecret))
                .retrieve()
                .bodyToMono(Map.class)
                .map(m -> (String) m.get("access_token"));
    }

    // ── Gestión de usuarios (GW-RF-14..22) ──────────────────────────────────

    /** GW-RF-14: lista paginada con búsqueda libre y filtro por atributo establecimiento. */
    public Mono<List<Map<String, Object>>> buscarUsuarios(
            String adminToken, String search, String establecimiento, int first, int max) {
        return adminClient.get()
                .uri(ub -> {
                    var b = ub.path("/admin/realms/{realm}/users")
                            .queryParam("briefRepresentation", false)
                            .queryParam("first", first)
                            .queryParam("max", max);
                    if (search != null && !search.isBlank()) b = b.queryParam("search", search);
                    if (establecimiento != null && !establecimiento.isBlank())
                        b = b.queryParam("q", "establecimiento:" + establecimiento);
                    return b.build(realm);
                })
                .headers(h -> h.setBearerAuth(adminToken))
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<>() {});
    }

    /** GW-RF-14: cuenta de usuarios para paginación. */
    public Mono<Long> contarUsuarios(String adminToken, String search, String establecimiento) {
        return adminClient.get()
                .uri(ub -> {
                    var b = ub.path("/admin/realms/{realm}/users/count");
                    if (search != null && !search.isBlank()) b = b.queryParam("search", search);
                    if (establecimiento != null && !establecimiento.isBlank())
                        b = b.queryParam("q", "establecimiento:" + establecimiento);
                    return b.build(realm);
                })
                .headers(h -> h.setBearerAuth(adminToken))
                .retrieve()
                .bodyToMono(Long.class);
    }

    /** GW-RF-14: usuarios por rol de realm (para filtro por rol). */
    public Mono<List<Map<String, Object>>> buscarUsuariosPorRol(
            String adminToken, String rol, int first, int max) {
        return adminClient.get()
                .uri(ub -> ub.path("/admin/realms/{realm}/roles/{rol}/users")
                        .queryParam("briefRepresentation", false)
                        .queryParam("first", first)
                        .queryParam("max", max)
                        .build(realm, rol))
                .headers(h -> h.setBearerAuth(adminToken))
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<>() {});
    }

    /** GW-RF-15: detalle de un usuario. */
    public Mono<Map<String, Object>> obtenerUsuario(String adminToken, String userId) {
        return adminClient.get()
                .uri("/admin/realms/{realm}/users/{id}", realm, userId)
                .headers(h -> h.setBearerAuth(adminToken))
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<>() {});
    }

    /** GW-RF-14/15: roles de realm asignados al usuario. */
    public Mono<List<Map<String, Object>>> obtenerRolesUsuario(String adminToken, String userId) {
        return adminClient.get()
                .uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", realm, userId)
                .headers(h -> h.setBearerAuth(adminToken))
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<>() {});
    }

    /** GW-RF-16: habilitar o deshabilitar un usuario. */
    public Mono<Void> cambiarEstado(String adminToken, String userId, boolean habilitado) {
        return adminClient.put()
                .uri("/admin/realms/{realm}/users/{id}", realm, userId)
                .headers(h -> h.setBearerAuth(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("enabled", habilitado))
                .retrieve()
                .toBodilessEntity()
                .then();
    }

    /** GW-RF-17: genera y establece contraseña temporal; devuelve la contraseña. */
    public Mono<String> resetearContrasena(String adminToken, String userId) {
        String temp = UUID.randomUUID().toString().replace("-", "").substring(0, 10) + "!Aa1";
        return adminClient.put()
                .uri("/admin/realms/{realm}/users/{id}/reset-password", realm, userId)
                .headers(h -> h.setBearerAuth(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("type", "password", "value", temp, "temporary", true))
                .retrieve()
                .toBodilessEntity()
                .thenReturn(temp);
    }

    // ── Creación de usuario ──────────────────────────────────────────────────

    /**
     * Crea el usuario en Keycloak y le asigna el rol de realm indicado.
     * Devuelve el ID interno del usuario en Keycloak.
     * Lanza {@link DuplicateUsuarioException} cuando Keycloak devuelve 409.
     */
    public Mono<String> crearUsuario(String adminToken, NuevoUsuarioKeycloak u) {
        Map<String, Object> cuerpo = Map.of(
                "username", u.username(),
                "email", u.email(),
                "firstName", u.firstName(),
                "lastName", u.lastName(),
                "enabled", true,
                "emailVerified", true,
                "attributes", Map.of(
                        "dni", List.of(u.dni()),
                        "cmp", u.cmp() == null ? List.of() : List.of(u.cmp()),
                        "establecimiento", u.establecimiento() == null ? List.of() : List.of(u.establecimiento())),
                "credentials", List.of(Map.of(
                        "type", "password",
                        "value", u.password(),
                        "temporary", false))
        );

        return adminClient.post()
                .uri("/admin/realms/{realm}/users", realm)
                .headers(h -> h.setBearerAuth(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo)
                .exchangeToMono(resp -> {
                    if (resp.statusCode().value() == 409) {
                        return resp.bodyToMono(String.class)
                                .flatMap(b -> Mono.error(new DuplicateUsuarioException()));
                    }
                    if (!resp.statusCode().is2xxSuccessful()) {
                        return resp.bodyToMono(String.class)
                                .flatMap(b -> Mono.error(new IllegalStateException(
                                        "Keycloak " + resp.statusCode() + ": " + b)));
                    }
                    String location = resp.headers().asHttpHeaders().getFirst("Location");
                    if (location == null) {
                        return Mono.error(new IllegalStateException("Keycloak no devolvió Location"));
                    }
                    String id = location.substring(location.lastIndexOf('/') + 1);
                    return Mono.just(id);
                })
                .flatMap(userId -> asignarRol(adminToken, userId, u.rol()).thenReturn(userId));
    }

    private Mono<Void> asignarRol(String adminToken, String userId, String rol) {
        return adminClient.get()
                .uri("/admin/realms/{realm}/roles/{rol}", realm, rol)
                .headers(h -> h.setBearerAuth(adminToken))
                .retrieve()
                .bodyToMono(Map.class)
                .flatMap(roleRep -> adminClient.post()
                        .uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", realm, userId)
                        .headers(h -> h.setBearerAuth(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(List.of(Map.of(
                                "id", roleRep.get("id"),
                                "name", roleRep.get("name"))))
                        .retrieve()
                        .toBodilessEntity())
                .then();
    }

    public record NuevoUsuarioKeycloak(
            String username, String email, String firstName, String lastName,
            String dni, String cmp, String establecimiento, String rol, String password) {}

    /** Lanzada cuando Keycloak devuelve 409 (nombre de usuario o DNI duplicado). */
    public static class DuplicateUsuarioException extends RuntimeException {
        public DuplicateUsuarioException() { super("Usuario ya existe en Keycloak"); }
    }
}
