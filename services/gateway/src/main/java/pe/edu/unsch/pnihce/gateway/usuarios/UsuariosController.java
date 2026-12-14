package pe.edu.unsch.pnihce.gateway.usuarios;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

/**
 * Gestión de usuarios del portal (GW-RF-14..GW-RF-17).
 * Solo ADMIN_ESTABLECIMIENTO y ADMIN_PLATAFORMA pueden acceder.
 */
@RestController
@RequestMapping("/api/v1/usuarios")
@RequiredArgsConstructor
public class UsuariosController {

    private final UsuariosService servicio;

    /** GW-RF-14 */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public Mono<UsuariosPageResponse> listar(
            @RequestParam(required = false) String rol,
            @RequestParam(required = false) String establecimiento,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal Jwt jwt) {
        return servicio.listar(jwt, rol, establecimiento, q, page, size);
    }

    /** GW-RF-15 */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public Mono<UsuarioResponse> obtener(
            @PathVariable String id,
            @AuthenticationPrincipal Jwt jwt) {
        return servicio.obtener(jwt, id);
    }

    /** GW-RF-16 */
    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasAnyRole('ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public Mono<ResponseEntity<Void>> cambiarEstado(
            @PathVariable String id,
            @RequestBody CambiarEstadoRequest req,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest httpReq) {
        String bearer = extractBearer(httpReq);
        return servicio.cambiarEstado(jwt, id, req.habilitado(), bearer)
                .thenReturn(ResponseEntity.<Void>noContent().build());
    }

    /** GW-RF-17 */
    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAnyRole('ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public Mono<ResetPasswordResponse> resetPassword(
            @PathVariable String id,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest httpReq) {
        return servicio.resetPassword(jwt, id, extractBearer(httpReq));
    }

    private static String extractBearer(HttpServletRequest req) {
        String h = req.getHeader("Authorization");
        return (h != null && h.startsWith("Bearer ")) ? h.substring(7) : null;
    }
}
