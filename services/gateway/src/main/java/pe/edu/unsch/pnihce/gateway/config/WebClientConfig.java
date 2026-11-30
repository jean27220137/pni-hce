package pe.edu.unsch.pnihce.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.server.resource.web.reactive.function.client.ServletBearerExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

    /**
     * Builder central. ServletBearerExchangeFilterFunction captura el Bearer
     * token del SecurityContextHolder en el thread servlet y lo propaga a
     * las llamadas reactivas salientes (MPI, Audit, Consent, FHIR adapters).
     */
    @Bean
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder()
            .codecs(c -> c.defaultCodecs().maxInMemorySize(2 * 1024 * 1024))
            .filter(new ServletBearerExchangeFilterFunction());
    }

    @Bean
    public WebClient webClient(WebClient.Builder builder) {
        return builder.build();
    }
}
