package pe.edu.unsch.pnihce.gateway.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.edu.unsch.pnihce.commons.firma.ResultadoVerificacion;
import pe.edu.unsch.pnihce.commons.firma.VerificadorFirma;
import pe.edu.unsch.pnihce.commons.firma.VerificadorLocal;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Configura el bean {@link VerificadorFirma} (ADR-0010).
 *
 * <p>En desarrollo apunta a la CA propia del prototipo (gen-ca.sh).
 * En producción se sustituye por {@code VerificadorFirmaPeru} (cliente del
 * Validador RENIEC) sin cambios en los servicios consumidores.
 *
 * <p>Fail-soft: si el PEM configurado no existe (p. ej. en containers sin PKI
 * montada todavía), devolvemos un verificador que marca cada firma como
 * "no verificable" en lugar de romper el startup del Gateway.
 */
@Configuration
@Slf4j
public class FirmaConfig {

    @Bean
    public VerificadorFirma verificadorFirma(
            @Value("${firma.ca-pem:}") String caPem) {
        if (caPem == null || caPem.isBlank() || !Files.exists(Path.of(caPem))) {
            log.warn("firma.ca-pem no configurado o archivo inexistente ({}); el verificador devolverá 'no verificable' para todas las firmas.", caPem);
            return jws -> ResultadoVerificacion.invalida("CA no configurada en este entorno");
        }
        log.info("Cargando CA de confianza desde {}", caPem);
        return VerificadorLocal.cargandoDesde(Path.of(caPem));
    }
}
