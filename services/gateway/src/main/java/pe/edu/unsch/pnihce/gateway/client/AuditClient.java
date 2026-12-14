package pe.edu.unsch.pnihce.gateway.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import pe.edu.unsch.pnihce.gateway.util.DniMask;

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

    /**
     * GW-RF-19: fire-and-forget para operaciones de gestión de usuarios
     * (ALTA_USUARIO, CAMBIO_ESTADO_USUARIO, RESET_PASSWORD).
     */
    public void registrarOperacion(String dniMasked, String dniHmac, String renipress,
                                   String operacion, boolean exitoso, Object usuario, String token) {
        Map<String, Object> body = new HashMap<>();
        if (dniMasked != null) body.put("dniMasked", dniMasked);
        if (dniHmac != null) body.put("dniHmac", dniHmac);
        body.put("usuario", usuario != null ? usuario.toString() : "sistema");
        body.put("renipressConsultado", renipress != null ? renipress : "PLATAFORMA");
        body.put("operacion", operacion);
        body.put("exitoso", exitoso);

        var req = webClient.post()
                .uri(auditBaseUrl + "/api/v1/audit/accesos")
                .contentType(MediaType.APPLICATION_JSON);
        if (token != null) req = req.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        req.bodyValue(body).retrieve().toBodilessEntity().onErrorComplete().subscribe();
    }

    /**
     * GW-RF-07: fire-and-forget; audit no debe bloquear la respuesta al usuario.
     * usuario y token se capturan en el hilo servlet (antes de la cadena reactiva)
     * y se pasan como parámetros para evitar pérdida de contexto en flatMap.
     * dniHmac es el HMAC-SHA256 del DNI real, para que el paciente pueda
     * consultar sus propios accesos (AUD-RF-06).
     */
    public void registrar(String dniMasked, String dniHmac, String renipressConsultado,
                          boolean exitoso, String usuario, String token) {
        Map<String, Object> body = new HashMap<>();
        body.put("dniMasked", dniMasked);
        if (dniHmac != null) body.put("dniHmac", dniHmac);
        body.put("usuario", usuario);
        body.put("renipressConsultado", renipressConsultado);
        body.put("operacion", "CONSULTA_HISTORIA");
        body.put("exitoso", exitoso);

        var req = webClient.post()
            .uri(auditBaseUrl + "/api/v1/audit/accesos")
            .contentType(MediaType.APPLICATION_JSON);
        if (token != null) req = req.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        req.bodyValue(body)
            .retrieve()
            .toBodilessEntity()
            .onErrorComplete()
            .subscribe();
    }

}
