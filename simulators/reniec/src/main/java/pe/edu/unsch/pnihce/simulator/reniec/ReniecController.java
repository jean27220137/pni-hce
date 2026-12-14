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

    private static final Map<String, PersonaRecord> REGISTRO = Map.ofEntries(
        // Pacientes del guion original
        Map.entry("71234567", new PersonaRecord("71234567", "Juan",     "Pérez Flores",       "M", "1985-03-15", "ACTIVO")),
        Map.entry("45678901", new PersonaRecord("45678901", "María",    "Torres Quispe",      "F", "1972-07-22", "ACTIVO")),
        Map.entry("48900123", new PersonaRecord("48900123", "Rosa",     "Medina Huamán",      "F", "1978-11-10", "ACTIVO")),
        Map.entry("70111222", new PersonaRecord("70111222", "Lucía",    "Ayala Sánchez",      "F", "1990-05-30", "ACTIVO")),
        // Pacientes adicionales del guion ampliado
        Map.entry("72345678", new PersonaRecord("72345678", "Carlos",   "Flores Quispe",      "M", "1988-04-20", "ACTIVO")),
        Map.entry("73456789", new PersonaRecord("73456789", "Ana",      "Medina Palomino",    "F", "1995-08-14", "ACTIVO")),
        Map.entry("74567890", new PersonaRecord("74567890", "Raúl",     "Palomino Ccente",    "M", "1965-03-18", "ACTIVO")),
        Map.entry("75678901", new PersonaRecord("75678901", "Luis",     "Cárdenas Sulca",     "M", "1970-11-25", "ACTIVO")),
        Map.entry("76789012", new PersonaRecord("76789012", "Sofía",    "Huanca Ríos",        "F", "2000-02-10", "ACTIVO")),
        // Pacientes especiales del guion (estado vacío / alta automática)
        Map.entry("60000001", new PersonaRecord("60000001", "Pedro",    "Ccente Quispe",      "M", "1992-04-08", "ACTIVO")),
        Map.entry("60000002", new PersonaRecord("60000002", "Gloria",   "Sulca Mendoza",      "F", "1998-12-22", "ACTIVO")),
        // Médicos ficticios del simulador (CMP)
        Map.entry("40000001", new PersonaRecord("40000001", "Juan",     "Pérez Flores",       "M", "1980-01-10", "ACTIVO")),
        Map.entry("40000002", new PersonaRecord("40000002", "María",    "Torres Quispe",      "F", "1984-06-12", "ACTIVO")),
        Map.entry("40000007", new PersonaRecord("40000007", "Carlos",   "Ramírez Huamán",     "M", "1975-11-09", "ACTIVO")),
        Map.entry("40000010", new PersonaRecord("40000010", "Roberto",  "Chávez Morales",     "M", "1978-05-12", "ACTIVO")),
        Map.entry("40000011", new PersonaRecord("40000011", "Carmen",   "Quispe Palomino",    "F", "1983-11-28", "ACTIVO")),
        Map.entry("40000012", new PersonaRecord("40000012", "Miguel",   "Huamán Flores",      "M", "1975-07-15", "ACTIVO")),
        Map.entry("41234567", new PersonaRecord("41234567", "Carlos",   "Ramírez Palomino",   "M", "1969-09-02", "ACTIVO")),
        Map.entry("00000000", new PersonaRecord("00000000", "DESCO",    "NOCIDO",             "M", "1900-01-01", "FALLECIDO"))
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
