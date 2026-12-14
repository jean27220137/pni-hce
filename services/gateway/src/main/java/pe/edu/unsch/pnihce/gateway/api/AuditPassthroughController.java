package pe.edu.unsch.pnihce.gateway.api;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import pe.edu.unsch.pnihce.gateway.usuarios.UsuariosService;
import reactor.core.publisher.Mono;

import java.util.List;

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
    public Mono<ResponseEntity<byte[]>> listarAccesos(
            @RequestParam(required = false) MultiValueMap<String, String> params) {
        return webClient.get()
            .uri(UriComponentsBuilder.fromUriString(auditBaseUrl)
                .path("/api/v1/audit/accesos")
                .queryParams(params != null ? params : new LinkedMultiValueMap<>())
                .build()
                .toUri())
            .exchangeToMono(RespuestaProxy::conCuerpo);
    }

    /** AUD-RF-06: paciente consulta sus propios accesos; el JWT contiene el claim "dni". */
    @GetMapping("/mis-accesos")
    @PreAuthorize("hasRole('PACIENTE')")
    public Mono<ResponseEntity<byte[]>> misAccesos(
            @RequestParam(required = false) MultiValueMap<String, String> params) {
        return webClient.get()
            .uri(UriComponentsBuilder.fromUriString(auditBaseUrl)
                .path("/api/v1/audit/mis-accesos")
                .queryParams(params != null ? params : new LinkedMultiValueMap<>())
                .build()
                .toUri())
            .exchangeToMono(RespuestaProxy::conCuerpo);
    }

    @GetMapping("/estadisticas")
    @PreAuthorize("isAuthenticated()")
    public Mono<ResponseEntity<byte[]>> estadisticas() {
        return webClient.get()
            .uri(auditBaseUrl + "/api/v1/audit/estadisticas")
            .exchangeToMono(RespuestaProxy::conCuerpo);
    }

    /**
     * GW-RF-11c: proxy a AUD-RF-08.
     * ADMIN_ESTABLECIMIENTO solo ve su propia sede: el gateway añade el filtro
     * ?establecimiento= extraído del claim del JWT, antes de reenviar al audit.
     */
    @GetMapping("/estadisticas/por-usuario")
    @PreAuthorize("hasAnyRole('AUDITOR','ADMIN_PLATAFORMA','ADMIN_ESTABLECIMIENTO')")
    public Mono<ResponseEntity<byte[]>> estadisticasPorUsuario(
            @AuthenticationPrincipal Jwt jwt) {
        List<String> roles = UsuariosService.extractRoles(jwt);
        boolean soloEstab = roles.contains("ADMIN_ESTABLECIMIENTO")
                && !roles.contains("AUDITOR")
                && !roles.contains("ADMIN_PLATAFORMA");
        String estab = soloEstab ? UsuariosService.extractEstablecimiento(jwt) : null;

        UriComponentsBuilder uri = UriComponentsBuilder
                .fromUriString(auditBaseUrl + "/api/v1/audit/estadisticas/por-usuario");
        if (estab != null) uri.queryParam("establecimiento", estab);

        return webClient.get()
                .uri(uri.build().toUri())
                .exchangeToMono(RespuestaProxy::conCuerpo);
    }
}
