package pe.edu.unsch.pnihce.simulator.cmp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Simulador del registro del Colegio Médico del Perú (CMP).
 * <p>
 * En producción se reemplaza por el cliente HTTP al endpoint real del CMP
 * (https://ws.cmp.org.pe/) sin cambiar el contrato REST.
 */
@SpringBootApplication
public class CmpSimulatorApplication {
    public static void main(String[] args) {
        SpringApplication.run(CmpSimulatorApplication.class, args);
    }
}
