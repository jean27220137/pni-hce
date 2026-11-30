package pe.edu.unsch.pnihce.simulator.reniec;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Endpoint único: GET /api/v1/reniec/dni/{dni}
 * <p>
 * Devuelve datos de identidad si el DNI existe en el "registro civil ficticio".
 * Retorna 404 si no existe y 400 si no cumple el formato de 8 dígitos.
 */
@RestController
@RequestMapping("/api/v1/reniec")
public class ReniecController {

    private static final Map<String, PersonaRecord> REGISTRO = Map.of(
        "71234567", new PersonaRecord("71234567", "Juan",     "Pérez Flores",       "M", "1985-03-15", "ACTIVO"),
        "45678901", new PersonaRecord("45678901", "María",    "Torres Quispe",      "F", "1972-07-22", "ACTIVO"),
        "48900123", new PersonaRecord("48900123", "Rosa",     "Medina Huamán",      "F", "1978-11-10", "ACTIVO"),
        "41234567", new PersonaRecord("41234567", "Carlos",   "Ramírez Palomino",   "M", "1969-09-02", "ACTIVO"),
        "70100100", new PersonaRecord("70100100", "Lucía",    "Ayala Sánchez",      "F", "1990-05-30", "ACTIVO"),
        "00000000", new PersonaRecord("00000000", "DESCO",    "NOCIDO",             "M", "1900-01-01", "FALLECIDO")
    );

    @GetMapping("/dni/{dni}")
    public ResponseEntity<Map<String, Object>> consultar(@PathVariable String dni) {
        if (dni == null || !dni.matches("\\d{8}")) {
            return ResponseEntity.badRequest().body(Map.of(
                "tipo", "https://reniec.gob.pe/errores/dni-invalido",
                "titulo", "DNI inválido",
                "detalle", "El DNI debe tener exactamente 8 dígitos numéricos."));
        }
        PersonaRecord p = REGISTRO.get(dni);
        if (p == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(Map.of(
            "dni",            p.dni(),
            "nombres",        p.nombres(),
            "apellidos",      p.apellidos(),
            "sexo",           p.sexo(),
            "fechaNacimiento", p.fechaNacimiento(),
            "estado",         p.estado(),
            "fuente",         "RENIEC-SIMULADOR-DEV"
        ));
    }

    record PersonaRecord(String dni, String nombres, String apellidos, String sexo, String fechaNacimiento, String estado) {}
}
