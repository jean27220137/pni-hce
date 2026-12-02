package pe.edu.unsch.pnihce.gateway.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.HashMap;
import java.util.Map;

@Component
public class AuditClient {

    private final WebClient webClient;
    private final String auditBaseUrl;

    public AuditClient(WebClient webClient,
                       @Value("${app.audit.base-url}") String auditBaseUrl) {
        this.webClient = webClient;
        this.auditBaseUrl = auditBaseUrl;
    }

    /** Fire-and-forget: audit no debe bloquear la respuesta al usuario. */
    public void registrar(String dniMasked, String renipressConsultado, boolean exitoso) {
        String usuario = usuarioActual();
        String token   = tokenActual();

        Map<String, Object> body = new HashMap<>();
        body.put("dniMasked", dniMasked);
        body.put("usuario", usuario);
        body.put("renipressConsultado", renipressConsultado);
        body.put("operacion", "CONSULTA_HISTORIA");
        body.put("exitoso", exitoso);

        var req = webClient.post()
            .uri(auditBaseUrl + "/api/v1/audit/accesos")
            .contentType(MediaType.APPLICATION_JSON);
        if (token != null) req.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        req.bodyValue(body)
            .retrieve()
            .toBodilessEntity()
            .onErrorComplete()
            .subscribe();
    }

    private String usuarioActual() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            Jwt jwt = jwtAuth.getToken();
            return jwt.getClaimAsString("preferred_username");
        }
        return auth != null ? auth.getName() : null;
    }

    private String tokenActual() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            return jwtAuth.getToken().getTokenValue();
        }
        return null;
    }

    public static String mask(String dni) {
        if (dni == null || dni.length() < 4) return "****";
        return dni.charAt(0) + "***" + dni.substring(dni.length() - 3);
    }
}
