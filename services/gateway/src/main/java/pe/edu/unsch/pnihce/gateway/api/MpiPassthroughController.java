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
 * GW-RF-09: proxy transparente al servicio MPI.
 * El token Bearer se propaga automáticamente via ServletBearerExchangeFilterFunction.
 * El servicio MPI aplica su propia validación de roles (defensa en profundidad).
 */
@RestController
@RequestMapping("/api/v1/mpi")
@RequiredArgsConstructor
public class MpiPassthroughController {

    private final WebClient webClient;

    @Value("${app.mpi.base-url}")
    private String mpiBaseUrl;

    @GetMapping("/pacientes/{dni}/establecimientos")
    @PreAuthorize("hasAnyRole('MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA')")
    public Mono<ResponseEntity<String>> buscarPaciente(@PathVariable String dni) {
        return webClient.get()
            .uri(mpiBaseUrl + "/api/v1/mpi/pacientes/{dni}/establecimientos", dni)
            .exchangeToMono(r -> r.toEntity(String.class));
    }

    @PutMapping(value = "/vinculos", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA','SERVICIO')")
    public Mono<ResponseEntity<Void>> registrarVinculo(@RequestBody String body) {
        return webClient.put()
            .uri(mpiBaseUrl + "/api/v1/mpi/vinculos")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body)
            .exchangeToMono(r -> r.toBodilessEntity());
    }

    @GetMapping("/establecimientos")
    @PreAuthorize("isAuthenticated()")
    public Mono<ResponseEntity<String>> listarEstablecimientos() {
        return webClient.get()
            .uri(mpiBaseUrl + "/api/v1/mpi/establecimientos")
            .exchangeToMono(r -> r.toEntity(String.class));
    }

    @GetMapping("/stats")
    @PreAuthorize("isAuthenticated()")
    public Mono<ResponseEntity<String>> stats() {
        return webClient.get()
            .uri(mpiBaseUrl + "/api/v1/mpi/stats")
            .exchangeToMono(r -> r.toEntity(String.class));
    }
}
