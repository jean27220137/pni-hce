package pe.edu.unsch.pnihce.simulator.clinica;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/**
 * MPI-RF-auto: alta automática de vínculo DNI ↔ CLINI0001 al registrar una atención.
 * Llama al Gateway con client credentials (sim-mpi-client / SERVICIO).
 */
@RestController
@RequestMapping("/atenciones")
@RequiredArgsConstructor
@Slf4j
public class AtencionController {

    private final WebClient webClient;
    private final OAuth2AuthorizedClientManager clientManager;

    @Value("${app.gateway.base-url:http://localhost:8080}")
    private String gatewayBaseUrl;

    @Value("${app.renipress:CLINI0001}")
    private String renipress;

    @PostMapping
    public ResponseEntity<Map<String, String>> registrar(@RequestBody Map<String, String> body) {
        String dni = body.get("dni");
        if (dni == null || !dni.matches("\\d{8}")) {
            return ResponseEntity.badRequest().body(Map.of("error", "dni inválido"));
        }

        String idLocal = "CLINI-HC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();

        try {
            registrarVinculoEnMpi(dni, idLocal);
            return ResponseEntity.ok(Map.of("idLocal", idLocal, "dni", dni, "renipress", renipress));
        } catch (RuntimeException ex) {
            log.warn("No se pudo registrar el vínculo MPI en {} ({})", renipress, ex.getClass().getSimpleName());
            return ResponseEntity.status(502).body(Map.of("error", "No se pudo registrar el vínculo en MPI"));
        }
    }

    private void registrarVinculoEnMpi(String dni, String idLocal) {
        String token = obtenerToken();
        Map<String, Object> req = Map.of(
                "dni", dni,
                "codigoRenipress", renipress,
                "idLocal", idLocal,
                "fechaAtencion", LocalDate.now().toString()
        );
        webClient.put()
                .uri(gatewayBaseUrl + "/api/v1/mpi/vinculos")
                .header("Authorization", "Bearer " + token)
                .bodyValue(req)
                .retrieve()
                .toBodilessEntity()
                .block(Duration.ofSeconds(5));
    }

    private String obtenerToken() {
        var request = OAuth2AuthorizeRequest
            .withClientRegistrationId("sim-mpi-client")
            .principal("sim-mpi-client")
            .build();
        var client = clientManager.authorize(request);
        if (client == null) throw new IllegalStateException("No se pudo obtener token de cliente");
        return client.getAccessToken().getTokenValue();
    }
}
