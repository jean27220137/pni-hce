package pe.edu.unsch.pnihce.gateway.api;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

/**
 * GW-RF-11: proxy de lectura al servicio Audit.
 * POST /accesos lo llama el Gateway internamente (AuditClient); no se expone aquí.
 * GET /mis-accesos se agrega en la sección de rol PACIENTE (AUD-RF-06).
 */
@RestController
@RequestMapping("/api/v1/audit")
@RequiredArgsConstructor
public class AuditPassthroughController {

    private final WebClient webClient;

    @Value("${app.audit.base-url}")
    private String auditBaseUrl;

    @GetMapping("/accesos")
    @PreAuthorize("hasAnyRole('AUDITOR','ADMIN_PLATAFORMA')")
    public Mono<ResponseEntity<String>> listarAccesos(
            @RequestParam(required = false) MultiValueMap<String, String> params) {
        return webClient.get()
            .uri(UriComponentsBuilder.fromUriString(auditBaseUrl)
                .path("/api/v1/audit/accesos")
                .queryParams(params != null ? params : new LinkedMultiValueMap<>())
                .build()
                .toUri())
            .exchangeToMono(r -> r.toEntity(String.class));
    }

    /** AUD-RF-06: paciente consulta sus propios accesos; el JWT contiene el claim "dni". */
    @GetMapping("/mis-accesos")
    @PreAuthorize("hasRole('PACIENTE')")
    public Mono<ResponseEntity<String>> misAccesos(
            @RequestParam(required = false) MultiValueMap<String, String> params) {
        return webClient.get()
            .uri(UriComponentsBuilder.fromUriString(auditBaseUrl)
                .path("/api/v1/audit/mis-accesos")
                .queryParams(params != null ? params : new LinkedMultiValueMap<>())
                .build()
                .toUri())
            .exchangeToMono(r -> r.toEntity(String.class));
    }

    @GetMapping("/estadisticas")
    @PreAuthorize("isAuthenticated()")
    public Mono<ResponseEntity<String>> estadisticas() {
        return webClient.get()
            .uri(auditBaseUrl + "/api/v1/audit/estadisticas")
            .exchangeToMono(r -> r.toEntity(String.class));
    }
}
