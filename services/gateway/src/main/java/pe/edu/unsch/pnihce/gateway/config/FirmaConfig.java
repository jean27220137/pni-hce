package pe.edu.unsch.pnihce.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.edu.unsch.pnihce.commons.firma.VerificadorFirma;
import pe.edu.unsch.pnihce.commons.firma.VerificadorLocal;

import java.nio.file.Path;

/**
 * Configura el bean {@link VerificadorFirma} (ADR-0010).
 *
 * <p>En desarrollo apunta a la CA propia del prototipo. En producción se
 * sustituye por un {@code VerificadorFirmaPeru} (cliente del Validador RENIEC)
 * sin cambios en los servicios consumidores.
 */
@Configuration
public class FirmaConfig {

    @Bean
    public VerificadorFirma verificadorFirma(
            @Value("${firma.ca-pem:../infra/pki/out/ca.cert.pem}") String caPem) {
        return VerificadorLocal.cargandoDesde(Path.of(caPem));
    }
}
