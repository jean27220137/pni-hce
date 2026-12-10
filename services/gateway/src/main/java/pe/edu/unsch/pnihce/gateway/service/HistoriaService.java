package pe.edu.unsch.pnihce.gateway.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import pe.edu.unsch.pnihce.commons.firma.ResultadoVerificacion;
import pe.edu.unsch.pnihce.commons.firma.VerificadorFirma;
import pe.edu.unsch.pnihce.gateway.api.dto.HistoriaResponse;
import pe.edu.unsch.pnihce.gateway.api.dto.HistoriaResponse.FirmaInfo;
import pe.edu.unsch.pnihce.gateway.client.AuditClient;
import pe.edu.unsch.pnihce.gateway.exception.AccesoDenegadoException;
import pe.edu.unsch.pnihce.gateway.util.DniMask;
import pe.edu.unsch.pnihce.gateway.client.ConsentClient;
import pe.edu.unsch.pnihce.gateway.client.FhirClient;
import pe.edu.unsch.pnihce.gateway.client.MpiClient;
import pe.edu.unsch.pnihce.commons.privacidad.DniPseudonimizador;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
@Slf4j
public class HistoriaService {

    private final MpiClient mpiClient;
    private final FhirClient fhirClient;
    private final ConsentClient consentClient;
    private final AuditClient auditClient;
    private final VerificadorFirma verificadorFirma;
    private final DniPseudonimizador pseudonimizador;

    public Mono<HistoriaResponse> obtenerHistoria(String dni) {
        String dniMasked = DniMask.mask(dni);
        String dniHmac   = pseudonimizador.pseudonimizar(dni);

        // Capturar contexto de seguridad en el hilo servlet ANTES de entrar a la cadena reactiva.
        // SecurityContextHolder es ThreadLocal; dentro de flatMap puede perderse.
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String usuario = extractUsuario(auth);
        String token   = extractToken(auth);

        return consentClient.tieneConsentimiento(dni)
            .flatMap(tieneConsent -> {
                if (!tieneConsent) {
                    log.info("Acceso denegado por falta de consentimiento para DNI {}", dniMasked);
                    registrarAudit(dniMasked, dniHmac, "CONSENT", false, usuario, token);
                    return Mono.error(new AccesoDenegadoException());
                }
                return mpiClient.buscarEstablecimientos(dni)
                    .flatMap(mpiResp -> Flux.fromIterable(mpiResp.establecimientos())
                        .flatMap(est -> fhirClient.getSummary(est.fhirBaseUrl(), est.idLocal())
                            .map(bf -> new HistoriaResponse.EstablecimientoResumen(
                                est.codigoRenipress(), est.nombre(), est.tipo(), est.sector(),
                                est.ultimaAtencion(), true, bf.bundle(), verificarFirma(bf.jws(), est.codigoRenipress())))
                            .defaultIfEmpty(new HistoriaResponse.EstablecimientoResumen(
                                est.codigoRenipress(), est.nombre(), est.tipo(), est.sector(),
                                est.ultimaAtencion(), false, null, null))
                            .doOnNext(r -> registrarAudit(dniMasked, dniHmac, est.codigoRenipress(), r.disponible(), usuario, token))
                        )
                        .collectList()
                        .map(lista -> new HistoriaResponse(dni, lista))
                    );
            });
    }

    private void registrarAudit(String dniMasked, String dniHmac, String renipress,
                                 boolean exitoso, String usuario, String token) {
        try {
            auditClient.registrar(dniMasked, dniHmac, renipress, exitoso, usuario, token);
        } catch (Exception ex) {
            log.warn("Audit no pudo registrar acceso para DNI {}: {}", dniMasked, ex.getMessage());
        }
    }

    private String extractUsuario(Authentication auth) {
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            Jwt jwt = jwtAuth.getToken();
            return jwt.getClaimAsString("preferred_username");
        }
        return auth != null ? auth.getName() : null;
    }

    private String extractToken(Authentication auth) {
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            return jwtAuth.getToken().getTokenValue();
        }
        return null;
    }

    private FirmaInfo verificarFirma(String jws, String renipress) {
        if (jws == null || jws.isBlank()) {
            return new FirmaInfo(false, "Bundle recibido sin firma JWS", null, null, null, null, null);
        }
        ResultadoVerificacion r = verificadorFirma.verificar(jws);
        if (!r.valida()) {
            log.warn("Firma inválida de establecimiento {}: {}", renipress, r.motivo());
            return new FirmaInfo(false, r.motivo(), null, null, null, null, null);
        }
        return new FirmaInfo(
                true,
                "OK",
                r.firmanteNombre(),
                r.firmanteCmp(),
                r.firmanteEstablecimiento(),
                r.certificadoValidoHasta() == null ? null : r.certificadoValidoHasta().toString(),
                r.certificadoSerial());
    }
}
