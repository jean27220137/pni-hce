package pe.edu.unsch.pnihce.simulator.clinica;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.tomcat.TomcatWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class ClinicaSimulatorApplication {
    public static void main(String[] args) {
        SpringApplication.run(ClinicaSimulatorApplication.class, args);
    }

    @Bean
    public WebServerFactoryCustomizer<TomcatWebServerFactory> tomcatHeaderSizeCustomizer() {
        return factory -> factory.addConnectorCustomizers(connector -> {
            connector.setProperty("maxHttpHeaderSize", "131072");
            connector.setProperty("maxHttpResponseHeaderSize", "131072");
        });
    }
}
