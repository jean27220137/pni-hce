package pe.edu.unsch.pnihce.gateway.usuarios;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * Cliente de los servicios externos de identidad (RENIEC y CMP).
 * En producción los endpoints apuntan a los servicios oficiales;
 * en desarrollo apuntan a los simuladores Spring Boot locales.
 */
@Service
public class IdentidadService {

    private final WebClient reniecClient;
    private final WebClient cmpClient;

    public IdentidadService(
            WebClient.Builder builder,
            @Value("${app.reniec.base-url:http://localhost:8093}") String reniecUrl,
            @Value("${app.cmp.base-url:http://localhost:8094}") String cmpUrl) {
        this.reniecClient = builder.baseUrl(reniecUrl).build();
        this.cmpClient    = builder.baseUrl(cmpUrl).build();
    }

    public Mono<DatosIdentidad> validarDni(String dni) {
        return reniecClient.get()
                .uri("/api/v1/reniec/dni/{dni}", dni)
                .retrieve()
                .bodyToMono(Map.class)
                .map(m -> new DatosIdentidad(
                        (String) m.get("dni"),
                        (String) m.get("nombres"),
                        (String) m.get("apellidos"),
                        "ACTIVO".equals(m.get("estado"))));
    }

    public Mono<DatosMedico> validarMedicoPorCmp(String cmp) {
        return cmpClient.get()
                .uri("/api/v1/cmp/{cmp}", cmp)
                .retrieve()
                .bodyToMono(Map.class)
                .map(m -> new DatosMedico(
                        (String) m.get("cmp"),
                        (String) m.get("dni"),
                        (String) m.get("nombreCompleto"),
                        (String) m.get("especialidad"),
                        Boolean.TRUE.equals(m.get("habilitado"))));
    }

    public record DatosIdentidad(String dni, String nombres, String apellidos, boolean activo) {
        public String nombreCompleto() {
            return nombres + " " + apellidos;
        }
    }

    public record DatosMedico(String cmp, String dni, String nombreCompleto,
                              String especialidad, boolean habilitado) {}
}
