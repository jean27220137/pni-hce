package pe.edu.unsch.pnihce.consent.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsch.pnihce.consent.api.dto.ConsentimientoRequest;
import pe.edu.unsch.pnihce.consent.api.dto.ConsentimientoResponse;
import pe.edu.unsch.pnihce.consent.service.ConsentService;

@RestController
@RequestMapping("/api/v1/consent")
@RequiredArgsConstructor
@Validated
public class ConsentController {

    private final ConsentService consentService;

    /** CONS-RF-01: consulta si el paciente tiene consentimiento activo. */
    @GetMapping("/pacientes/{dni}")
    @PreAuthorize("hasAnyRole('MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public ResponseEntity<ConsentimientoResponse> consultar(
            @PathVariable
            @Pattern(regexp = "\\d{8}", message = "El DNI debe tener exactamente 8 dígitos")
            String dni) {

        return consentService.consultar(dni)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** CONS-RF-02: registra o actualiza el consentimiento (idempotente). */
    @PutMapping("/pacientes/{dni}")
    @PreAuthorize("hasAnyRole('MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public ResponseEntity<ConsentimientoResponse> registrar(
            @PathVariable
            @Pattern(regexp = "\\d{8}", message = "El DNI debe tener exactamente 8 dígitos")
            String dni,
            @Valid @RequestBody ConsentimientoRequest req) {

        ConsentService.RegistrarResult result = consentService.registrar(dni, req);
        return result.esNuevo()
                ? ResponseEntity.status(201).body(result.response())
                : ResponseEntity.ok(result.response());
    }
}
