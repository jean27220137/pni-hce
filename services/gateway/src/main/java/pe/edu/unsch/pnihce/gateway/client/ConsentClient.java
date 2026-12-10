package pe.edu.unsch.pnihce.gateway.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import pe.edu.unsch.pnihce.gateway.exception.ServicioNoDisponibleException;
import reactor.core.publisher.Mono;

@Component
public class ConsentClient {

    private final WebClient webClient;
    private final String consentBaseUrl;

    public ConsentClient(WebClient webClient,
                         @Value("${app.consent.base-url}") String consentBaseUrl) {
        this.webClient = webClient;
        this.consentBaseUrl = consentBaseUrl;
    }

    /**
     * GW-RF-02 (fail-closed):
     *   200 + GRANTED  → true
     *   200 + REVOKED  → false → 403
     *   404            → false → 403 (no registrado = sin consentimiento)
     *   cualquier otro → Mono.error(ServicioNoDisponibleException) → 503
     */
    public Mono<Boolean> tieneConsentimiento(String dni) {
        return webClient.get()
            .uri(consentBaseUrl + "/api/v1/consent/pacientes/{dni}", dni)
            .retrieve()
            .bodyToMono(ConsentResponse.class)
            .map(r -> "GRANTED".equals(r.estado()))
            .onErrorResume(WebClientResponseException.NotFound.class,
                           ex -> Mono.just(false))
            .onErrorResume(ex -> Mono.error(new ServicioNoDisponibleException("consent")));
    }

    public record ConsentResponse(String estado, String actualizadoEn) {}
}
