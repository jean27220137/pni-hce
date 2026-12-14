package pe.edu.unsch.pnihce.gateway.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pe.edu.unsch.pnihce.commons.firma.VerificadorFirma;
import pe.edu.unsch.pnihce.gateway.client.AuditClient;
import pe.edu.unsch.pnihce.gateway.client.ConsentClient;
import pe.edu.unsch.pnihce.gateway.client.FhirClient;
import pe.edu.unsch.pnihce.gateway.client.MpiClient;
import reactor.core.publisher.Mono;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class HistoriaControllerRbacTest {

    @Autowired MockMvc mvc;
    @MockitoBean ConsentClient consentClient;
    @MockitoBean MpiClient mpiClient;
    @MockitoBean FhirClient fhirClient;
    @MockitoBean AuditClient auditClient;
    @MockitoBean VerificadorFirma verificadorFirma;

    private static final String DNI = "71234567";

    // GW-RF-08: AUDITOR → 403 (antes de llamar a consent/mpi)
    @Test
    void obtenerHistoria_rolAuditor_devuelve403() throws Exception {
        mvc.perform(get("/api/v1/pacientes/{dni}/historia", DNI)
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AUDITOR"))))
            .andExpect(status().isForbidden());

        verifyNoInteractions(consentClient, mpiClient, fhirClient);
    }

    // GW-RF-08: sin autenticación → 401
    @Test
    void obtenerHistoria_sinAutenticacion_devuelve401() throws Exception {
        mvc.perform(get("/api/v1/pacientes/{dni}/historia", DNI))
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(consentClient, mpiClient, fhirClient);
    }

    // GW-RF-08: MEDICO → pasa RBAC y llega al pipeline de consent/mpi
    @Test
    void obtenerHistoria_rolMedico_accedeAlPipeline() throws Exception {
        when(consentClient.tieneConsentimiento(DNI)).thenReturn(Mono.just(true));
        when(mpiClient.buscarEstablecimientos(DNI)).thenReturn(
            Mono.just(new MpiClient.MpiResponse(DNI, Collections.emptyList(), "db")));
        doNothing().when(auditClient).registrar(anyString(), anyString(), anyString(), anyBoolean(), any(), any());

        MvcResult res = mvc.perform(get("/api/v1/pacientes/{dni}/historia", DNI)
                .with(jwt().jwt(j -> j.claim("preferred_username", "medico-test"))
                           .authorities(new SimpleGrantedAuthority("ROLE_MEDICO"))))
            .andReturn();

        if (res.getRequest().isAsyncStarted()) {
            mvc.perform(asyncDispatch(res)).andExpect(status().isOk());
        } else {
            assertThat(res.getResponse().getStatus()).isEqualTo(200);
        }

        verify(consentClient).tieneConsentimiento(DNI);
    }
}
