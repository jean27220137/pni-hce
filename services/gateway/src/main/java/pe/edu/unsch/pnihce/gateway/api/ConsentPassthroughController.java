package pe.edu.unsch.pnihce.gateway.api;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * GW-RF-10: proxy transparente al servicio Consent.
 * El token Bearer se propaga automáticamente via ServletBearerExchangeFilterFunction.
 */
@RestController
@RequestMapping("/api/v1/consent")
@RequiredArgsConstructor
public class ConsentPassthroughController {

    private final WebClient webClient;

    @Value("${app.consent.base-url}")
    private String consentBaseUrl;

    @GetMapping("/pacientes/{dni}")
    @PreAuthorize("isAuthenticated()")
    public Mono<ResponseEntity<String>> consultar(@PathVariable String dni) {
        return webClient.get()
            .uri(consentBaseUrl + "/api/v1/consent/pacientes/{dni}", dni)
            .exchangeToMono(r -> r.toEntity(String.class));
    }

    @PutMapping(value = "/pacientes/{dni}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public Mono<ResponseEntity<String>> registrar(
            @PathVariable String dni,
            @RequestBody String body) {
        return webClient.put()
            .uri(consentBaseUrl + "/api/v1/consent/pacientes/{dni}", dni)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body)
            .exchangeToMono(r -> r.toEntity(String.class));
    }
}
