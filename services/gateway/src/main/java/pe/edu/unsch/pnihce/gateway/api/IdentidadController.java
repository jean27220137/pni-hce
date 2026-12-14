package pe.edu.unsch.pnihce.gateway.api;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsch.pnihce.gateway.usuarios.IdentidadService;
import reactor.core.publisher.Mono;

/**
 * GW-RF-21/22: proxy de los simuladores RENIEC y CMP para que el frontend
 * pueda validar DNI y CMP antes del registro sin llamar directamente a los simuladores.
 */
@RestController
@RequestMapping("/api/v1/identidad")
@RequiredArgsConstructor
public class IdentidadController {

    private final IdentidadService identidad;

    /** GW-RF-21: validar DNI en RENIEC. */
    @GetMapping("/dni/{dni}")
    @PreAuthorize("hasAnyRole('ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public Mono<IdentidadService.DatosIdentidad> validarDni(@PathVariable String dni) {
        return identidad.validarDni(dni);
    }

    /** GW-RF-22: validar médico por CMP. */
    @GetMapping("/cmp/{cmp}")
    @PreAuthorize("hasAnyRole('ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public Mono<IdentidadService.DatosMedico> validarCmp(@PathVariable String cmp) {
        return identidad.validarMedicoPorCmp(cmp);
    }
}
