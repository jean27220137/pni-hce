package pe.edu.unsch.pnihce.simulator.clinica;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.edu.unsch.pnihce.commons.firma.FirmadorJws;

import java.nio.file.Path;

@Configuration
public class FirmadorConfig {

    /**
     * Médica titular de la clínica (CMP 67890).
     */
    @Bean
    public FirmadorJws firmadorJws(
            @Value("${firma.medico.key:../infra/pki/out/medico_cmp_67890.key.pem}") String keyPath,
            @Value("${firma.medico.cert:../infra/pki/out/medico_cmp_67890.cert.pem}") String certPath) {
        return new FirmadorJws(
                FirmadorJws.cargarLlavePrivadaPem(Path.of(keyPath)),
                FirmadorJws.cargarCertificadoPem(Path.of(certPath)));
    }
}
