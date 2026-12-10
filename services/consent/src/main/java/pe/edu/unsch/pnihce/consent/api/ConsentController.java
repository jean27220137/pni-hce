package pe.edu.unsch.pnihce.consent.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsch.pnihce.consent.api.dto.ConsentimientoRequest;
import pe.edu.unsch.pnihce.consent.api.dto.ConsentimientoResponse;
import pe.edu.unsch.pnihce.consent.domain.Consentimiento;
import pe.edu.unsch.pnihce.consent.repository.ConsentimientoRepository;
import pe.edu.unsch.pnihce.consent.util.DniHasher;

@RestController
@RequestMapping("/api/v1/consent")
@RequiredArgsConstructor
@Validated
public class ConsentController {

    private final ConsentimientoRepository repo;
    private final DniHasher dniHasher;

    /** CONS-RF-01: consulta si el paciente tiene consentimiento activo. */
    @GetMapping("/pacientes/{dni}")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public ResponseEntity<ConsentimientoResponse> consultar(
            @PathVariable
            @Pattern(regexp = "\\d{8}", message = "El DNI debe tener exactamente 8 dígitos")
            String dni) {

        return repo.findByDniHash(dniHasher.hash(dni))
            .map(c -> ResponseEntity.ok(new ConsentimientoResponse(c.getEstado(), c.getActualizadoEn())))
            .orElse(ResponseEntity.notFound().build());
    }

    /** CONS-RF-02: registra o actualiza el consentimiento (idempotente). */
    @PutMapping("/pacientes/{dni}")
    @Transactional
    @PreAuthorize("hasAnyRole('MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public ResponseEntity<ConsentimientoResponse> registrar(
            @PathVariable
            @Pattern(regexp = "\\d{8}", message = "El DNI debe tener exactamente 8 dígitos")
            String dni,
            @Valid @RequestBody ConsentimientoRequest req) {

        String hash = dniHasher.hash(dni);
        Consentimiento c = repo.findByDniHash(hash).orElseGet(Consentimiento::new);

        boolean esNuevo = c.getId() == null;
        c.setDniHash(hash);
        c.setEstado(req.estado());
        c.setEstablecimientoOrigen(req.establecimientoOrigen());
        c.setObservacion(req.observacion());
        repo.save(c);

        var resp = ResponseEntity.ok(new ConsentimientoResponse(c.getEstado(), c.getActualizadoEn()));
        return esNuevo ? ResponseEntity.status(201).body(resp.getBody()) : resp;
    }
}
