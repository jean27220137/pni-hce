package pe.edu.unsch.pnihce.consent.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.unsch.pnihce.consent.api.dto.ConsentimientoRequest;
import pe.edu.unsch.pnihce.consent.api.dto.ConsentimientoResponse;
import pe.edu.unsch.pnihce.consent.domain.Consentimiento;
import pe.edu.unsch.pnihce.consent.repository.ConsentimientoRepository;
import pe.edu.unsch.pnihce.consent.util.DniHasher;

import java.time.Duration;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConsentService {

    private static final Duration CACHE_TTL = Duration.ofSeconds(60);
    private static final String CACHE_PREFIX = "consent:hash:";

    private final ConsentimientoRepository repo;
    private final DniHasher dniHasher;
    private final RedisTemplate<String, Object> redisTemplate;

    public record RegistrarResult(ConsentimientoResponse response, boolean esNuevo) {}

    /** CONS-RF-01 + CONS-RNF-02: consulta con caché Redis TTL 60 s */
    @Transactional(readOnly = true)
    public Optional<ConsentimientoResponse> consultar(String dni) {
        String hash = dniHasher.hash(dni);
        String cacheKey = CACHE_PREFIX + hash;

        // CONS-RNF-02: Redis puede fallar — WARN y continuar contra DB
        try {
            Object cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached instanceof ConsentimientoResponse resp) {
                log.debug("Consulta consentimiento fuente=cache");
                return Optional.of(resp);
            }
        } catch (Exception e) {
            log.warn("Redis no disponible al leer caché consent: {}", e.getMessage());
        }

        return repo.findByDniHash(hash).map(c -> {
            ConsentimientoResponse resp = new ConsentimientoResponse(c.getEstado(), c.getActualizadoEn());
            try {
                redisTemplate.opsForValue().set(cacheKey, resp, CACHE_TTL);
            } catch (Exception e) {
                log.warn("Redis no disponible al escribir caché consent: {}", e.getMessage());
            }
            log.debug("Consulta consentimiento fuente=db");
            return resp;
        });
    }

    /** CONS-RF-02 + CONS-RNF-02: registra o actualiza e invalida caché */
    @Transactional
    public RegistrarResult registrar(String dni, ConsentimientoRequest req) {
        String hash = dniHasher.hash(dni);
        var existente = repo.findByDniHash(hash);
        boolean esNuevo = existente.isEmpty();

        Consentimiento c = existente.orElseGet(Consentimiento::new);
        c.setDniHash(hash);
        c.setEstado(req.estado());
        c.setEstablecimientoOrigen(req.establecimientoOrigen());
        c.setObservacion(req.observacion());
        repo.save(c);

        // CONS-RNF-02: invalidar caché
        try {
            redisTemplate.delete(CACHE_PREFIX + hash);
        } catch (Exception e) {
            log.warn("Redis no disponible al invalidar caché consent: {}", e.getMessage());
        }

        return new RegistrarResult(new ConsentimientoResponse(c.getEstado(), c.getActualizadoEn()), esNuevo);
    }
}
