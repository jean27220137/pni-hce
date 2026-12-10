package pe.edu.unsch.pnihce.audit.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.edu.unsch.pnihce.commons.privacidad.DniPseudonimizador;

@Configuration
public class PseudonimizerConfig {

    @Bean
    public DniPseudonimizador dniPseudonimizador(@Value("${app.audit.dni-pepper}") String pepper) {
        return new DniPseudonimizador(pepper);
    }
}
