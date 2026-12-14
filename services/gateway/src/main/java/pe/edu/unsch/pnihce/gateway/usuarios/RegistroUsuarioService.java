package pe.edu.unsch.pnihce.gateway.usuarios;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.unsch.pnihce.gateway.client.AuditClient;
import pe.edu.unsch.pnihce.gateway.util.DniMask;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Set;

/**
 * Orquesta el alta de un usuario del portal PNI-HCE (ADR-0011).
 *
 * <ol>
 *   <li>Valida que el DNI exista y esté activo en RENIEC.</li>
 *   <li>Si el rol es MEDICO: valida que la colegiatura CMP esté activa en el CMP.</li>
 *   <li>Crea el usuario en Keycloak (vía Admin API) con rol, DNI, CMP y establecimiento
 *       como atributos; devuelve los datos combinados de RENIEC + CMP + Keycloak.</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RegistroUsuarioService {

    private static final Set<String> ROLES_VALIDOS =
            Set.of("MEDICO", "ADMIN_ESTABLECIMIENTO", "AUDITOR", "ADMIN_PLATAFORMA");

    private final IdentidadService identidad;
    private final KeycloakAdminClient keycloak;
    private final AuditClient auditClient;

    /** GW-RF-18: validación de rol del solicitante antes de procesar el alta. */
    public Mono<RegistroUsuarioResponse> registrar(RegistroUsuarioRequest req, Jwt jwt, String bearerToken) {
        if (!ROLES_VALIDOS.contains(req.rol())) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Rol no válido: " + req.rol() + ". Valores permitidos: " + ROLES_VALIDOS));
        }

        // GW-RF-18: restricciones por rol del administrador
        List<String> callerRoles = UsuariosService.extractRoles(jwt);
        if (callerRoles.contains("ADMIN_ESTABLECIMIENTO")) {
            if (!"MEDICO".equals(req.rol())) {
                return Mono.error(new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "ADMIN_ESTABLECIMIENTO solo puede crear usuarios con rol MEDICO"));
            }
            String callerEstab = UsuariosService.extractEstablecimiento(jwt);
            if (callerEstab != null && req.codigoRenipress() != null
                    && !callerEstab.equals(req.codigoRenipress())) {
                return Mono.error(new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "No puede crear usuarios en un establecimiento diferente al suyo"));
            }
        } else if (callerRoles.contains("ADMIN_PLATAFORMA")) {
            if (!Set.of("MEDICO", "ADMIN_ESTABLECIMIENTO", "AUDITOR").contains(req.rol())) {
                return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "ADMIN_PLATAFORMA solo puede crear MEDICO, ADMIN_ESTABLECIMIENTO o AUDITOR"));
            }
        }

        return identidad.validarDni(req.dni())
                .onErrorResume(e -> Mono.error(new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY, "DNI no encontrado en RENIEC: " + req.dni())))
                .flatMap(datosDni -> {
                    if (!datosDni.activo()) {
                        return Mono.error(new ResponseStatusException(
                                HttpStatus.UNPROCESSABLE_ENTITY,
                                "El DNI " + req.dni() + " figura como inactivo en RENIEC"));
                    }
                    if ("MEDICO".equals(req.rol())) {
                        return validarMedico(req, datosDni, jwt, bearerToken);
                    }
                    return crear(req, datosDni, null, jwt, bearerToken);
                });
    }

    private Mono<RegistroUsuarioResponse> validarMedico(RegistroUsuarioRequest req,
                                                        IdentidadService.DatosIdentidad datosDni,
                                                        Jwt jwt, String bearerToken) {
        if (req.cmp() == null || req.cmp().isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El número CMP es obligatorio para el rol MEDICO"));
        }
        return identidad.validarMedicoPorCmp(req.cmp())
                .onErrorResume(e -> Mono.error(new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY, "CMP no encontrado: " + req.cmp())))
                .flatMap(medico -> {
                    if (!medico.habilitado()) {
                        return Mono.error(new ResponseStatusException(
                                HttpStatus.UNPROCESSABLE_ENTITY,
                                "El médico con CMP " + req.cmp() + " no está habilitado"));
                    }
                    if (!medico.dni().equals(req.dni())) {
                        return Mono.error(new ResponseStatusException(
                                HttpStatus.UNPROCESSABLE_ENTITY,
                                "El DNI asociado al CMP no coincide con el registrado"));
                    }
                    return crear(req, datosDni, medico, jwt, bearerToken);
                });
    }

    private Mono<RegistroUsuarioResponse> crear(RegistroUsuarioRequest req,
                                                IdentidadService.DatosIdentidad datosDni,
                                                IdentidadService.DatosMedico medico,
                                                Jwt jwt,
                                                String bearerToken) {
        String username = generarUsername(datosDni.nombres(), datosDni.apellidos());
        var payload = new KeycloakAdminClient.NuevoUsuarioKeycloak(
                username,
                req.email(),
                datosDni.nombres(),
                datosDni.apellidos(),
                req.dni(),
                medico == null ? null : medico.cmp(),
                req.codigoRenipress(),
                req.rol(),
                req.password());

        log.info("Registrando usuario rol={} dni={} cmp={}", req.rol(),
                enmascarar(req.dni()), medico == null ? "-" : medico.cmp());

        return keycloak.obtenerTokenAdmin()
                .flatMap(token -> keycloak.crearUsuario(token, payload))
                .onErrorMap(KeycloakAdminClient.DuplicateUsuarioException.class,
                        e -> new ResponseStatusException(HttpStatus.CONFLICT,
                                "Ya existe un usuario con ese nombre de usuario o DNI"))
                .doOnNext(idKc -> auditClient.registrarOperacion(
                        DniMask.mask(req.dni()), null,
                        req.codigoRenipress() != null ? req.codigoRenipress() : "PLATAFORMA",
                        "ALTA_USUARIO", true,
                        jwt.getClaim("preferred_username"), bearerToken))
                .map(idKc -> new RegistroUsuarioResponse(
                        username,
                        req.dni(),
                        datosDni.nombreCompleto(),
                        req.rol(),
                        req.codigoRenipress(),
                        idKc));
    }

    private String generarUsername(String nombres, String apellidos) {
        String nombre = nombres.toLowerCase().split("\\s+")[0];
        String apellido = apellidos.toLowerCase().split("\\s+")[0];
        return (nombre.charAt(0) + "." + apellido).replaceAll("[^a-z0-9.]", "");
    }

    private String enmascarar(String dni) {
        if (dni == null || dni.length() < 4) return "****";
        return dni.charAt(0) + "***" + dni.substring(dni.length() - 3);
    }
}
