package pe.edu.unsch.pnihce.gateway.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;

@Component
@Slf4j
public class FhirClient {

    private final WebClient webClient;

    @Value("${app.http.timeout-ms:5000}")
    private int timeoutMs;

    public FhirClient(WebClient webClient) {
        this.webClient = webClient;
    }

    /**
     * Resultado del $summary: el bundle FHIR + el JWS devuelto por el adaptador
     * en el header {@code X-FHIR-Bundle-Signature} (vacío si el adaptador no firma).
     */
    public record BundleFirmado(Map<String, Object> bundle, String jws) {}

    @SuppressWarnings("unchecked")
    public Mono<BundleFirmado> getSummary(String fhirBaseUrl, String idLocal) {
        return webClient.get()
            .uri(fhirBaseUrl + "/Patient/{id}/$summary", idLocal)
            .retrieve()
            .toEntity((Class<Map<String, Object>>) (Class<?>) Map.class)
            .timeout(Duration.ofMillis(timeoutMs))
            .filter(resp -> resp.getStatusCode().is2xxSuccessful() && resp.hasBody())
            .map(resp -> {
                HttpHeaders h = resp.getHeaders();
                String jws = h.getFirst("X-FHIR-Bundle-Signature");
                return new BundleFirmado(resp.getBody(), jws);
            })
            .onErrorResume(WebClientResponseException.NotFound.class, ex -> Mono.empty())
            .onErrorResume(ex -> {
                log.warn("FhirClient: error al consultar {}/{}: {}", fhirBaseUrl, idLocal, ex.getMessage());
                return Mono.empty();
            });
    }
}
