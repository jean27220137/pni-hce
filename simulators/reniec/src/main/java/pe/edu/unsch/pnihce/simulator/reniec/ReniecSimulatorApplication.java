package pe.edu.unsch.pnihce.simulator.reniec;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Simulador del servicio de consulta de identidad de RENIEC.
 * <p>
 * En producción se reemplaza por el cliente HTTP al endpoint real de RENIEC
 * (https://api.reniec.gob.pe/) sin cambiar el contrato REST.
 */
@SpringBootApplication
public class ReniecSimulatorApplication {
    public static void main(String[] args) {
        SpringApplication.run(ReniecSimulatorApplication.class, args);
    }
}
