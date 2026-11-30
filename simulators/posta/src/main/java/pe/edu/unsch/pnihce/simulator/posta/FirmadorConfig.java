package pe.edu.unsch.pnihce.simulator.posta;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.edu.unsch.pnihce.commons.firma.FirmadorJws;

import java.nio.file.Path;

@Configuration
public class FirmadorConfig {

    /**
     * El médico titular de la posta firma los Bundles FHIR emitidos.
     * Archivos esperados (generados por {@code infra/pki/gen-ca.sh}):
     *   - {@code medico_cmp_12345.key.pem}
     *   - {@code medico_cmp_12345.cert.pem}
     */
    @Bean
    public FirmadorJws firmadorJws(
            @Value("${firma.medico.key:../infra/pki/out/medico_cmp_12345.key.pem}") String keyPath,
            @Value("${firma.medico.cert:../infra/pki/out/medico_cmp_12345.cert.pem}") String certPath) {
        return new FirmadorJws(
                FirmadorJws.cargarLlavePrivadaPem(Path.of(keyPath)),
                FirmadorJws.cargarCertificadoPem(Path.of(certPath)));
    }
}
