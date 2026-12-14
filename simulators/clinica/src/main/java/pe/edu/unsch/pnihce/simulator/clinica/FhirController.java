package pe.edu.unsch.pnihce.simulator.clinica;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsch.pnihce.commons.firma.FirmadorJws;

import java.util.ArrayList;
import java.util.Map;

@RestController
@RequestMapping("/fhir")
public class FhirController {

    private static final String SYSTEM = "http://clinica-clini0001.privado.pe/his/patients";

    private final FirmadorJws firmador;
    private final ObjectMapper mapper = JsonMapper.builder().build();

    public FhirController(FirmadorJws firmador) {
        this.firmador = firmador;
    }

    private static final Map<String, PatientRecord> PATIENTS = Map.of(
        "CLINI-HC-000101", new PatientRecord(
            "CLINI-HC-000101", "Pérez Flores", "Juan", "male", "1985-03-15",
            new ConditionRecord[]{ new ConditionRecord("C1", "M54.5", "Lumbalgia", "2026-09-15"),
                                   new ConditionRecord("C2", "F41.1", "Trastorno de ansiedad generalizada", "2025-06-01") }, "Látex", "Paracetamol"),
        "CLINI-HC-000102", new PatientRecord(
            "CLINI-HC-000102", "Medina Huamán", "Rosa", "female", "1978-11-10",
            new ConditionRecord[]{ new ConditionRecord("C1", "O80", "Parto único espontáneo", "2026-08-20") }, "Níquel", "Sulfato ferroso")
    );

    @GetMapping(value = "/Patient/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> getPatient(@PathVariable String id) {
        PatientRecord p = PATIENTS.get(id);
        if (p == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(buildPatient(p));
    }

    @GetMapping(value = "/Patient/{id}/$summary", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> getSummary(@PathVariable String id) {
        PatientRecord p = PATIENTS.get(id);
        if (p == null) return ResponseEntity.notFound().build();
        Map<String, Object> bundle = buildBundle(p);
        String jws = firmador.firmar(mapper.writeValueAsString(bundle));
        return ResponseEntity.ok()
                .header("X-FHIR-Bundle-Signature", jws)
                .body(bundle);
    }

    private Map<String, Object> buildPatient(PatientRecord p) {
        return Map.of(
            "resourceType", "Patient",
            "id", p.id(),
            "identifier", new Object[]{ Map.of("system", SYSTEM, "value", p.id()) },
            "name", new Object[]{ Map.of("use", "official", "family", p.family(), "given", new String[]{ p.given() }) },
            "gender", p.gender(),
            "birthDate", p.birthDate()
        );
    }

    private Map<String, Object> buildBundle(PatientRecord p) {
        var entries = new ArrayList<Map<String, Object>>();
        entries.add(Map.of("resource", buildPatient(p)));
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
