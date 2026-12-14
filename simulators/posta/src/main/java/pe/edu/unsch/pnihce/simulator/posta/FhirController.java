package pe.edu.unsch.pnihce.simulator.posta;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsch.pnihce.commons.firma.FirmadorJws;

import java.util.Map;

@RestController
@RequestMapping("/fhir")
public class FhirController {

    private static final String SYSTEM = "http://posta-posta0001.minsa.gob.pe/his/patients";

    private final FirmadorJws firmador;
    private final ObjectMapper mapper = JsonMapper.builder().build();

    public FhirController(FirmadorJws firmador) {
        this.firmador = firmador;
    }

    // Pacientes simulados: idLocal → datos FHIR
    private static final Map<String, PatientRecord> PATIENTS = Map.of(
        "POSTA-HC-000981", new PatientRecord(
            "POSTA-HC-000981", "Pérez Flores", "Juan", "male", "1985-03-15",
            new ConditionRecord[]{ new ConditionRecord("C1", "J18.9", "Neumonía no especificada", "2026-10-05"),
                                   new ConditionRecord("C2", "I10",   "Hipertensión esencial",   "2024-03-15") }, "Polen", "Losartán"),
        "POSTA-HC-000982", new PatientRecord(
            "POSTA-HC-000982", "Torres Quispe", "María", "female", "1972-07-22",
            new ConditionRecord[]{ new ConditionRecord("C1", "E11",   "Diabetes mellitus tipo 2", "2023-01-20") }, "Ácaros del polvo", "Metformina"),
        "POSTA-HC-000983", new PatientRecord(
            "POSTA-HC-000983", "Ayala Sánchez", "Lucía", "female", "1990-05-30",
            new ConditionRecord[]{ new ConditionRecord("C1", "J30.9", "Rinitis alérgica", "2026-10-17") },
            "Epitelio de gato", "Loratadina")
    );

    @GetMapping(value = "/Patient/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> getPatient(@PathVariable String id) {
        PatientRecord p = PATIENTS.get(id);
        if (p == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(buildPatient(p, SYSTEM));
    }

    @GetMapping(value = "/Patient/{id}/$summary", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> getSummary(@PathVariable String id) {
        PatientRecord p = PATIENTS.get(id);
        if (p == null) return ResponseEntity.notFound().build();
        Map<String, Object> bundle = buildBundle(p, SYSTEM);
        String jws = firmador.firmar(mapper.writeValueAsString(bundle));
        return ResponseEntity.ok()
                .header("X-FHIR-Bundle-Signature", jws)
                .body(bundle);
    }

    static Map<String, Object> buildPatient(PatientRecord p, String system) {
        return Map.of(
            "resourceType", "Patient",
            "id", p.id(),
            "identifier", new Object[]{ Map.of("system", system, "value", p.id()) },
            "name", new Object[]{ Map.of("use", "official", "family", p.family(), "given", new String[]{ p.given() }) },
            "gender", p.gender(),
            "birthDate", p.birthDate()
        );
    }

    static Map<String, Object> buildBundle(PatientRecord p, String system) {
        var entries = new java.util.ArrayList<Map<String, Object>>();
        entries.add(Map.of("resource", buildPatient(p, system)));
        for (var c : p.conditions()) {
            entries.add(Map.of("resource", Map.of(
                "resourceType", "Condition",
                "id", c.id(),
                "subject", Map.of("reference", "Patient/" + p.id()),
                "code", Map.of("coding", new Object[]{ Map.of("system", "http://hl7.org/fhir/sid/icd-10", "code", c.code(), "display", c.display()) }),
                "onsetDateTime", c.onset()
            )));
        }
        entries.add(Map.of("resource", Map.of(
            "resourceType", "AllergyIntolerance",
            "id", "A1",
            "patient", Map.of("reference", "Patient/" + p.id()),
            "criticality", "low",
            "code", Map.of("text", p.allergy())
        )));
        entries.add(Map.of("resource", Map.of(
            "resourceType", "MedicationStatement",
            "id", "M1",
            "subject", Map.of("reference", "Patient/" + p.id()),
            "status", "active",
            "medicationCodeableConcept", Map.of("text", p.medication())
        )));
        return Map.of(
            "resourceType", "Bundle",
            "id", "summary-" + p.id(),
            "type", "searchset",
            "total", entries.size(),
            "entry", entries
        );
    }

    record PatientRecord(String id, String family, String given, String gender, String birthDate, ConditionRecord[] conditions,
                         String allergy, String medication) {}
    record ConditionRecord(String id, String code, String display, String onset) {}
}
