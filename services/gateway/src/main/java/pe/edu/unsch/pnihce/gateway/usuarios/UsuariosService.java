package pe.edu.unsch.pnihce.gateway.usuarios;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.unsch.pnihce.gateway.client.AuditClient;
import pe.edu.unsch.pnihce.gateway.util.DniMask;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Orquesta las operaciones de gestión de usuarios del portal (GW-RF-14..GW-RF-19).
 * Delega la persistencia en Keycloak Admin API vía {@link KeycloakAdminClient}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UsuariosService {

    private static final Set<String> ROLES_PORTAL =
            Set.of("MEDICO", "ADMIN_ESTABLECIMIENTO", "AUDITOR", "ADMIN_PLATAFORMA", "PACIENTE");

    private final KeycloakAdminClient keycloak;
    private final AuditClient auditClient;

    // ── GW-RF-14: listar ────────────────────────────────────────────────────

    public Mono<UsuariosPageResponse> listar(
            Jwt jwt, String rolFilter, String establecimientoFilter, String q, int page, int size) {
        List<String> callerRoles = extractRoles(jwt);
        boolean esAdminEstab = callerRoles.contains("ADMIN_ESTABLECIMIENTO");
        String efectivoEstab = esAdminEstab ? extractEstablecimiento(jwt) : establecimientoFilter;

        return keycloak.obtenerTokenAdmin().flatMap(token -> {
            if (rolFilter != null && !rolFilter.isBlank()) {
                return listarPorRolConFiltroEnMemoria(token, rolFilter, efectivoEstab, page, size);
            }
            return listarConFiltroKeycloak(token, q, efectivoEstab, page, size);
        });
    }

    private Mono<UsuariosPageResponse> listarConFiltroKeycloak(
            String token, String q, String estab, int page, int size) {
        int first = page * size;
        return Mono.zip(
                keycloak.buscarUsuarios(token, q, estab, first, size),
                keycloak.contarUsuarios(token, q, estab)
        ).flatMap(t -> enriquecerYMapear(token, t.getT1(), page, size, t.getT2()));
    }

    private Mono<UsuariosPageResponse> listarPorRolConFiltroEnMemoria(
            String token, String rol, String estab, int page, int size) {
        return keycloak.buscarUsuariosPorRol(token, rol, 0, 500).flatMap(todos -> {
            var filtrados = estab != null
                    ? todos.stream().filter(u -> estab.equals(getAttr(u, "establecimiento"))).toList()
                    : todos;
            long total = filtrados.size();
            int from = page * size;
            var pagina = from < filtrados.size()
                    ? filtrados.subList(from, Math.min(from + size, filtrados.size()))
                    : List.<Map<String, Object>>of();
            return enriquecerYMapear(token, pagina, page, size, total);
        });
    }

    private Mono<UsuariosPageResponse> enriquecerYMapear(
            String token, List<Map<String, Object>> usuarios, int page, int size, long total) {
        return Flux.fromIterable(usuarios)
                .flatMap(u -> keycloak.obtenerRolesUsuario(token, (String) u.get("id"))
                        .map(roles -> toResponse(u, roles))
                        .onErrorReturn(toResponse(u, List.of())))
                .collectList()
                .map(items -> new UsuariosPageResponse(items, page, size, total,
                        (int) Math.ceil((double) total / size)));
    }

    // ── GW-RF-15: detalle ───────────────────────────────────────────────────

    public Mono<UsuarioResponse> obtener(Jwt jwt, String userId) {
        List<String> callerRoles = extractRoles(jwt);
        String efectivoEstab = callerRoles.contains("ADMIN_ESTABLECIMIENTO")
                ? extractEstablecimiento(jwt) : null;

        return keycloak.obtenerTokenAdmin().flatMap(token ->
                Mono.zip(
                        keycloak.obtenerUsuario(token, userId),
                        keycloak.obtenerRolesUsuario(token, userId)
                ).map(t -> toResponse(t.getT1(), t.getT2()))
                .flatMap(resp -> {
                    if (efectivoEstab != null && !efectivoEstab.equals(resp.establecimiento())) {
                        return Mono.error(new ResponseStatusException(HttpStatus.FORBIDDEN,
                                "No tiene permiso para ver este usuario"));
                    }
                    return Mono.just(resp);
                }));
    }

    // ── GW-RF-16: cambiar estado ─────────────────────────────────────────────

    public Mono<Void> cambiarEstado(Jwt jwt, String userId, boolean habilitado, String bearerToken) {
        String callerSub = jwt.getSubject();
        if (callerSub != null && callerSub.equals(userId) && !habilitado) {
            return Mono.error(new ResponseStatusException(HttpStatus.CONFLICT,
                    "Un usuario no puede deshabilitarse a sí mismo"));
        }
        return keycloak.obtenerTokenAdmin().flatMap(token ->
                keycloak.cambiarEstado(token, userId, habilitado)
                .doOnSuccess(v -> {
                    String op = habilitado ? "CAMBIO_ESTADO_USUARIO" : "CAMBIO_ESTADO_USUARIO";
                    auditClient.registrarOperacion(null, null, "PLATAFORMA", op, true,
                            jwt.getClaim("preferred_username"), bearerToken);
                    log.info("Usuario {} {} por {}", userId,
                            habilitado ? "habilitado" : "deshabilitado",
                            jwt.getClaim("preferred_username"));
                }));
    }

    // ── GW-RF-17: reset password ─────────────────────────────────────────────

    public Mono<ResetPasswordResponse> resetPassword(Jwt jwt, String userId, String bearerToken) {
        return keycloak.obtenerTokenAdmin().flatMap(token ->
                keycloak.resetearContrasena(token, userId)
                .doOnNext(pwd -> {
                    auditClient.registrarOperacion(null, null, "PLATAFORMA", "RESET_PASSWORD", true,
                            jwt.getClaim("preferred_username"), bearerToken);
                    log.info("Reset password para usuario {} por {}",
                            userId, jwt.getClaim("preferred_username"));
                })
                .map(ResetPasswordResponse::new));
    }

    // ── Mapeo ────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private UsuarioResponse toResponse(Map<String, Object> u, List<Map<String, Object>> roles) {
        String id = (String) u.get("id");
        String username = (String) u.get("username");
        String firstName = nvl(u.get("firstName"));
        String lastName = nvl(u.get("lastName"));
        String email = (String) u.get("email");
        Boolean enabled = (Boolean) u.get("enabled");
        Long created = u.get("createdTimestamp") instanceof Number n ? n.longValue() : null;

        Map<String, List<String>> attrs = (Map<String, List<String>>) u.get("attributes");
        String establecimiento = firstAttr(attrs, "establecimiento");
        String cmp = firstAttr(attrs, "cmp");
        String dni = firstAttr(attrs, "dni");

        List<String> roleNames = roles.stream()
                .map(r -> (String) r.get("name"))
                .filter(ROLES_PORTAL::contains)
                .toList();

        return new UsuarioResponse(id, username,
                (firstName + " " + lastName).strip(),
                email, roleNames, establecimiento, cmp,
                dni != null ? DniMask.mask(dni) : null,
                Boolean.TRUE.equals(enabled), created);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String firstAttr(Map<String, List<String>> attrs, String key) {
        if (attrs == null) return null;
        List<String> v = attrs.get(key);
        return (v != null && !v.isEmpty()) ? v.get(0) : null;
    }

    private String getAttr(Map<String, Object> user, String key) {
        @SuppressWarnings("unchecked")
        Map<String, List<String>> attrs = (Map<String, List<String>>) user.get("attributes");
        return firstAttr(attrs, key);
    }

    private static String nvl(Object o) {
        return o instanceof String s ? s : "";
    }

    @SuppressWarnings("unchecked")
    public static List<String> extractRoles(Jwt jwt) {
        Map<String, Object> ra = jwt.getClaimAsMap("realm_access");
        if (ra == null) return List.of();
        Object r = ra.get("roles");
        if (!(r instanceof List<?> list)) return List.of();
        return list.stream().map(Object::toString).toList();
    }

    public static String extractEstablecimiento(Jwt jwt) {
        Object c = jwt.getClaim("establecimiento");
        if (c instanceof String s) return s;
        if (c instanceof List<?> l && !l.isEmpty()) return l.get(0).toString();
        return null;
    }
}
