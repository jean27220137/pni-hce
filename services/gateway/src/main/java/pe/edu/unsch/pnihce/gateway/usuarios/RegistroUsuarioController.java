package pe.edu.unsch.pnihce.gateway.usuarios;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Registro de usuarios del portal (ADR-0011).
 * Solo lo pueden invocar {@code ADMIN_ESTABLECIMIENTO} o {@code ADMIN_PLATAFORMA}.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class RegistroUsuarioController {

    private final RegistroUsuarioService servicio;

    @PostMapping("/registro")
    @PreAuthorize("hasAnyRole('ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public Mono<ResponseEntity<RegistroUsuarioResponse>> registrar(@Valid @RequestBody RegistroUsuarioRequest req) {
        return servicio.registrar(req)
                .map(resp -> ResponseEntity.status(HttpStatus.CREATED).body(resp));
    }
}
