package pe.edu.unsch.pnihce.gateway.usuarios;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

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
        this.tokenClient = builder.baseUrl(baseUrl).build();
        this.adminClient = builder.baseUrl(baseUrl).build();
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

    /**
     * Crea el usuario en Keycloak y le asigna el rol de realm indicado.
     * Devuelve el ID interno del usuario en Keycloak.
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
                    String location = resp.headers().asHttpHeaders().getFirst("Location");
                    if (location == null) {
                        return resp.bodyToMono(String.class)
                                .flatMap(body -> Mono.error(new IllegalStateException(
                                        "Keycloak no devolvió Location (status " + resp.statusCode() + "): " + body)));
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
}
