package pe.edu.unsch.pnihce.audit.api;

import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import pe.edu.unsch.pnihce.audit.api.dto.AccesoResponse;
import pe.edu.unsch.pnihce.audit.api.dto.EstadisticasPorUsuario;
import pe.edu.unsch.pnihce.audit.api.dto.EstadisticasResponse;
import pe.edu.unsch.pnihce.audit.api.dto.RegistrarAccesoRequest;
import pe.edu.unsch.pnihce.audit.domain.Acceso;
import pe.edu.unsch.pnihce.audit.repository.AccesoRepository;
import pe.edu.unsch.pnihce.commons.privacidad.DniPseudonimizador;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AccesoRepository repo;
    private final DniPseudonimizador pseudonimizador;

    /**
     * AUD-RF-01: registra el evento; usuario se toma del JWT, el campo del body es ignorado.
     * AUD-RF-05: inmutabilidad garantizada por trigger DB (V3__audit_inmutable.sql).
     */
    @PostMapping("/accesos")
    @PreAuthorize("hasAnyRole('MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public ResponseEntity<Void> registrar(@Valid @RequestBody RegistrarAccesoRequest req,
                                          @AuthenticationPrincipal Jwt jwt) {
        Acceso a = new Acceso();
        a.setDniMasked(req.dniMasked());
        a.setDniHmac(req.dniHmac());
        a.setUsuario(jwt != null ? jwt.getClaimAsString("preferred_username") : null);
        a.setEstablecimientoOrigen(req.establecimientoOrigen());
        a.setRenipressConsultado(req.renipressConsultado());
        a.setOperacion(req.operacion());
        a.setExitoso(req.exitoso());
        a.setDetalle(req.detalle());
        repo.save(a);
        return ResponseEntity.created(null).build();
    }

    /** AUD-RF-02: Listado paginado con filtros (desde/hasta/operacion/exitoso). */
    @GetMapping("/accesos")
    @PreAuthorize("hasAnyRole('AUDITOR','ADMIN_PLATAFORMA')")
    public Map<String, Object> listar(
            @RequestParam(required = false) OffsetDateTime desde,
            @RequestParam(required = false) OffsetDateTime hasta,
            @RequestParam(required = false) String operacion,
            @RequestParam(required = false) Boolean exitoso,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Specification<Acceso> spec = (root, query, cb) -> {
            var preds = new ArrayList<Predicate>();
            if (desde != null)     preds.add(cb.greaterThanOrEqualTo(root.get("creadoEn"), desde));
            if (hasta != null)     preds.add(cb.lessThanOrEqualTo(root.get("creadoEn"), hasta));
            if (operacion != null) preds.add(cb.equal(root.get("operacion"), operacion));
            if (exitoso != null)   preds.add(cb.equal(root.get("exitoso"), exitoso));
            return preds.isEmpty() ? cb.conjunction() : cb.and(preds.toArray(new Predicate[0]));
        };

        Page<Acceso> p = repo.findAll(spec,
                PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "creadoEn")));

        List<AccesoResponse> items = p.getContent().stream().map(this::toResponse).toList();

        return Map.of(
                "items", items,
                "page", p.getNumber(),
                "size", p.getSize(),
                "totalElements", p.getTotalElements(),
                "totalPages", p.getTotalPages());
    }

    /**
     * AUD-RF-06: paciente consulta sus propios accesos.
     * El DNI se extrae del claim "dni" del JWT (atributo de realm Keycloak).
     */
    @GetMapping("/mis-accesos")
    @PreAuthorize("hasRole('PACIENTE')")
    public Map<String, Object> misAccesos(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        String dni = jwt.getClaimAsString("dni");
        if (dni == null || !dni.matches("\\d{8}")) {
            return Map.of("items", List.of(), "page", 0, "size", size,
                    "totalElements", 0L, "totalPages", 0);
        }

        String hmac = pseudonimizador.pseudonimizar(dni);
        Page<Acceso> p = repo.findByDniHmacOrderByCreadoEnDesc(hmac,
                PageRequest.of(page, Math.min(size, 100)));

        return Map.of(
                "items", p.getContent().stream().map(this::toResponse).toList(),
                "page", p.getNumber(),
                "size", p.getSize(),
                "totalElements", p.getTotalElements(),
                "totalPages", p.getTotalPages());
    }

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    /** AUD-RF-03 / AUD-RF-07: Estadísticas globales. "Hoy" se calcula en zona America/Lima. */
    @GetMapping("/estadisticas")
    @PreAuthorize("isAuthenticated()")
    public EstadisticasResponse estadisticas() {
        long total = repo.count();
        OffsetDateTime inicioDia = LocalDate.now(LIMA).atStartOfDay(LIMA).toOffsetDateTime();
        long hoy = repo.countByCreadoEnAfter(inicioDia);
        long exitosos = repo.countByExitoso(true);
        long fallidos = repo.countByExitoso(false);
        double tasa = total == 0 ? 0.0 : (double) exitosos / total * 100.0;
        return new EstadisticasResponse(total, hoy, exitosos, fallidos, Math.round(tasa * 100.0) / 100.0);
    }

    /**
     * AUD-RF-08: conteo de consultas del día por usuario.
     * El gateway pasa ?establecimiento= para ADMIN_ESTABLECIMIENTO; AUDITOR y ADMIN_PLATAFORMA
     * no envían el parámetro y reciben todos los usuarios.
     */
    @GetMapping("/estadisticas/por-usuario")
    @PreAuthorize("hasAnyRole('AUDITOR','ADMIN_PLATAFORMA','ADMIN_ESTABLECIMIENTO')")
    public List<EstadisticasPorUsuario> estadisticasPorUsuario(
            @RequestParam(required = false) String establecimiento) {
        OffsetDateTime inicioDia = LocalDate.now(LIMA).atStartOfDay(LIMA).toOffsetDateTime();
        return repo.contarPorUsuario(inicioDia, establecimiento).stream()
                .map(row -> new EstadisticasPorUsuario((String) row[0], (long) row[1]))
                .toList();
    }

    private AccesoResponse toResponse(Acceso a) {
        return new AccesoResponse(
                a.getId(),
                a.getDniMasked(),
                a.getUsuario(),
                a.getEstablecimientoOrigen(),
                a.getRenipressConsultado(),
                a.getOperacion(),
                a.isExitoso(),
                a.getDetalle(),
                a.getCreadoEn());
    }
}
