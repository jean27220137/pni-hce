package pe.edu.unsch.pnihce.simulator.cmp;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Registro ficticio del Colegio Médico del Perú.
 * <p>
 * GET /api/v1/cmp/{nroCmp}        → consulta por número de colegiatura
 * GET /api/v1/cmp?dni={dni}       → consulta por DNI del profesional
 */
@RestController
@RequestMapping("/api/v1/cmp")
public class CmpController {

    private static final Map<String, MedicoRecord> POR_CMP = Map.of(
        "12345", new MedicoRecord("12345", "71234567", "Juan Pérez Flores",       "MEDICINA GENERAL",     "ACTIVO",   "2020-06-15"),
        "67890", new MedicoRecord("67890", "45678901", "María Torres Quispe",     "PEDIATRÍA",            "ACTIVO",   "2018-09-01"),
        "33333", new MedicoRecord("33333", "48900123", "Carlos Ramírez Huamán",   "CIRUGÍA GENERAL",      "ACTIVO",   "2015-02-10"),
        "99999", new MedicoRecord("99999", "41234567", "Juan Impostor",           "MEDICINA GENERAL",     "SUSPENDIDO","2010-01-01")
    );

    @GetMapping("/{nroCmp}")
    public ResponseEntity<Map<String, Object>> consultarPorCmp(@PathVariable String nroCmp) {
        MedicoRecord m = POR_CMP.get(nroCmp);
        if (m == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(aMap(m));
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> consultarPorDni(@RequestParam String dni) {
        return POR_CMP.values().stream()
                .filter(m -> dni.equals(m.dni()))
                .findFirst()
                .map(m -> ResponseEntity.ok(aMap(m)))
                .orElse(ResponseEntity.notFound().build());
    }

    private Map<String, Object> aMap(MedicoRecord m) {
        return Map.of(
            "cmp",            m.cmp(),
            "dni",            m.dni(),
            "nombreCompleto", m.nombreCompleto(),
            "especialidad",   m.especialidad(),
            "estado",         m.estado(),
            "fechaColegiatura", m.fechaColegiatura(),
            "habilitado",     "ACTIVO".equals(m.estado()),
            "fuente",         "CMP-SIMULADOR-DEV"
        );
    }

    record MedicoRecord(String cmp, String dni, String nombreCompleto, String especialidad,
                        String estado, String fechaColegiatura) {}
}
