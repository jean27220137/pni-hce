package pe.edu.unsch.pnihce.gateway.client;

import io.netty.channel.ChannelOption;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;
import java.util.Map;

@Component
@Slf4j
public class FhirClient {

    private final WebClient webClient;

    @Value("${app.http.timeout-ms:5000}")
    private int timeoutMs;

    public FhirClient(WebClient.Builder builder) {
        // Use a plain WebClient (no ServletBearerExchangeFilterFunction) so FHIR
        // requests to the simulators don't carry the caller's bearer token.
        // GET /fhir/Patient/** is permitAll() on the simulators.
        this.webClient = WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(
                        HttpClient.create().option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 2000)))
                .codecs(c -> c.defaultCodecs().maxInMemorySize(2 * 1024 * 1024))
                .build();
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
            .bodyToMono((Class<Map<String, Object>>) (Class<?>) Map.class)
            .timeout(Duration.ofMillis(timeoutMs))
            .map(body -> {
                // JWS is in the body (simulators embed it to avoid Tomcat response header size limit)
                String jws = (String) body.remove("x-jws-signature");
                return new BundleFirmado(body, jws);
            })
            .onErrorResume(WebClientResponseException.NotFound.class, ex -> Mono.empty())
            .onErrorResume(ex -> {
                log.warn("FhirClient: error al consultar {}/{}: {}", fhirBaseUrl, idLocal, ex.getMessage());
                return Mono.empty();
            });
    }
}
