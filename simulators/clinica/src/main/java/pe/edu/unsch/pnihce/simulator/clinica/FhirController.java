package pe.edu.unsch.pnihce.simulator.clinica;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsch.pnihce.commons.firma.FirmadorJws;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/fhir")
public class FhirController {

    private final FirmadorJws firmador;
    private final ObjectMapper mapper = JsonMapper.builder().build();

    public FhirController(FirmadorJws firmador) {
        this.firmador = firmador;
    }

    @GetMapping(value = "/Patient/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> getPatient(@PathVariable String id) {
        Map<String, Object> bundle = loadBundle(id);
        if (bundle == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(extractPatient(bundle));
    }

    @GetMapping(value = "/Patient/{id}/$summary", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> getSummary(@PathVariable String id) {
        Map<String, Object> bundle = loadBundle(id);
        if (bundle == null) return ResponseEntity.notFound().build();
        String jws = firmador.firmar(mapper.writeValueAsString(bundle));
        // JWS embedded in body to avoid Tomcat response header size limit (Tomcat 11, 8 KB default)
        Map<String, Object> response = new java.util.LinkedHashMap<>(bundle);
        response.put("x-jws-signature", jws);
        return ResponseEntity.ok().body(response);
    }

    private Map<String, Object> loadBundle(String id) {
        try {
            var resource = new ClassPathResource("fhir/pacientes/" + id + ".json");
            return mapper.readValue(resource.getInputStream(),
                    new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractPatient(Map<String, Object> bundle) {
        var entries = (List<Map<String, Object>>) bundle.getOrDefault("entry", List.of());
        for (var entry : entries) {
            var res = (Map<String, Object>) entry.get("resource");
            if (res != null && "Patient".equals(res.get("resourceType"))) return res;
        }
        return bundle;
    }
}
