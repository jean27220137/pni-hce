package pe.edu.unsch.pnihce.gateway.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import pe.edu.unsch.pnihce.commons.firma.VerificadorFirma;
import pe.edu.unsch.pnihce.gateway.client.AuditClient;
import pe.edu.unsch.pnihce.gateway.client.ConsentClient;
import pe.edu.unsch.pnihce.gateway.client.FhirClient;
import pe.edu.unsch.pnihce.gateway.client.MpiClient;
import pe.edu.unsch.pnihce.gateway.exception.ServicioNoDisponibleException;
import reactor.core.publisher.Mono;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "MEDICO")
class HistoriaControllerTest {

    @Autowired MockMvc mvc;

    @MockitoBean ConsentClient consentClient;
    @MockitoBean MpiClient mpiClient;
    @MockitoBean FhirClient fhirClient;
    @MockitoBean AuditClient auditClient;
    @MockitoBean VerificadorFirma verificadorFirma;

    private static final String DNI = "71234567";

    /**
     * El controller retorna Mono&lt;ResponseEntity&gt;, Spring MVC lo procesa como async.
     * MockMvc requiere un asyncDispatch para esperar la resolución del Mono.
     */
    private ResultActions perform(MockHttpServletRequestBuilder req) throws Exception {
        MvcResult res = mvc.perform(req).andReturn();
        if (res.getRequest().isAsyncStarted()) {
            return mvc.perform(asyncDispatch(res));
        }
        return mvc.perform(req);
    }

    private MpiClient.EstablecimientoVinculo estPosta() {
        return new MpiClient.EstablecimientoVinculo(
            "POSTA0001", "Puesto de Salud Demo", "POSTA", "MINSA",
            "http://posta:8091/fhir", "POSTA-HC-001", "2026-11-01");
    }

    // GW-RF-01: flujo completo — devuelve historia con establecimientos
    @Test
    void obtenerHistoria_conConsentimiento_devuelveHistoria() throws Exception {
        when(consentClient.tieneConsentimiento(DNI)).thenReturn(Mono.just(true));
        when(mpiClient.buscarEstablecimientos(DNI)).thenReturn(
            Mono.just(new MpiClient.MpiResponse(DNI, List.of(estPosta()), "db")));
        when(fhirClient.getSummary(anyString(), anyString())).thenReturn(
            Mono.just(new FhirClient.BundleFirmado(Map.of("resourceType", "Bundle"), null)));
        doNothing().when(auditClient).registrar(anyString(), anyString(), anyString(), anyBoolean(), any(), any());

        perform(get("/api/v1/pacientes/{dni}/historia", DNI))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dni").value(DNI))
            .andExpect(jsonPath("$.establecimientos", hasSize(1)))
            .andExpect(jsonPath("$.establecimientos[0].disponible").value(true))
            .andExpect(jsonPath("$.establecimientos[0].codigoRenipress").value("POSTA0001"));
    }

    // GW-RF-02: sin consentimiento → 403 ProblemDetail
    @Test
    void obtenerHistoria_sinConsentimiento_devuelve403() throws Exception {
        when(consentClient.tieneConsentimiento(DNI)).thenReturn(Mono.just(false));

        perform(get("/api/v1/pacientes/{dni}/historia", DNI))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.title").value("Consentimiento requerido"));

        verifyNoInteractions(mpiClient, fhirClient);
    }

    // GW-RF-03: DNI inválido → 400
    @Test
    void obtenerHistoria_dniInvalido_devuelve400() throws Exception {
        mvc.perform(get("/api/v1/pacientes/1234/historia"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.title").exists());

        verifyNoInteractions(consentClient, mpiClient, fhirClient);
    }

    // GW-RF-05: adaptador FHIR falla → establecimiento con disponible=false
    @Test
    void obtenerHistoria_fhirFalla_disponibleFalse() throws Exception {
        when(consentClient.tieneConsentimiento(DNI)).thenReturn(Mono.just(true));
        when(mpiClient.buscarEstablecimientos(DNI)).thenReturn(
            Mono.just(new MpiClient.MpiResponse(DNI, List.of(estPosta()), "db")));
        when(fhirClient.getSummary(anyString(), anyString())).thenReturn(Mono.empty());
        doNothing().when(auditClient).registrar(anyString(), anyString(), anyString(), anyBoolean(), any(), any());

        perform(get("/api/v1/pacientes/{dni}/historia", DNI))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.establecimientos[0].disponible").value(false));
    }

    // GW-RF-04: sin establecimientos en MPI → lista vacía (no error)
    @Test
    void obtenerHistoria_sinEstablecimientos_devuelveListaVacia() throws Exception {
        when(consentClient.tieneConsentimiento(DNI)).thenReturn(Mono.just(true));
        when(mpiClient.buscarEstablecimientos(DNI)).thenReturn(
            Mono.just(new MpiClient.MpiResponse(DNI, Collections.emptyList(), "db")));

        perform(get("/api/v1/pacientes/{dni}/historia", DNI))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.establecimientos", hasSize(0)));

        verifyNoInteractions(fhirClient);
    }

    // GW-RF-07: acceso denegado por consentimiento también se audita (exitoso=false)
    @Test
    void obtenerHistoria_sinConsentimiento_registraAuditFallido() throws Exception {
        when(consentClient.tieneConsentimiento(DNI)).thenReturn(Mono.just(false));

        perform(get("/api/v1/pacientes/{dni}/historia", DNI))
            .andExpect(status().isForbidden());

        verify(auditClient).registrar(anyString(), anyString(), eq("CONSENT"), eq(false), any(), any());
    }

    // GW-RF-02 / GW-RNF-02: consent caído → 503 (fail-closed, no fail-open)
    @Test
    void obtenerHistoria_consentCaido_devuelve503() throws Exception {
        when(consentClient.tieneConsentimiento(DNI))
            .thenReturn(Mono.error(new ServicioNoDisponibleException("consent")));

        perform(get("/api/v1/pacientes/{dni}/historia", DNI))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.title").value("Servicio de consentimiento no disponible"));

        verifyNoInteractions(mpiClient, fhirClient);
    }

    // GW-RNF-02: fallo del AuditClient no bloquea la respuesta
    @Test
    void obtenerHistoria_auditClientFalla_respuestaOk() throws Exception {
        when(consentClient.tieneConsentimiento(DNI)).thenReturn(Mono.just(true));
        when(mpiClient.buscarEstablecimientos(DNI)).thenReturn(
            Mono.just(new MpiClient.MpiResponse(DNI, List.of(estPosta()), "db")));
        when(fhirClient.getSummary(anyString(), anyString())).thenReturn(
            Mono.just(new FhirClient.BundleFirmado(Map.of("resourceType", "Bundle"), null)));
        doThrow(new RuntimeException("audit down")).when(auditClient).registrar(anyString(), anyString(), anyString(), anyBoolean(), any(), any());

        perform(get("/api/v1/pacientes/{dni}/historia", DNI))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dni").value(DNI));
    }

    // GW-RF-07: audit se llama para cada establecimiento
    @Test
    void obtenerHistoria_llamaAuditPorCadaEstablecimiento() throws Exception {
        var est2 = new MpiClient.EstablecimientoVinculo(
            "CLINI0001", "Clínica Demo", "CLINICA", "PRIVADO",
            "http://clinica:8092/fhir", "CLINI-HC-001", "2026-10-15");

        when(consentClient.tieneConsentimiento(DNI)).thenReturn(Mono.just(true));
        when(mpiClient.buscarEstablecimientos(DNI)).thenReturn(
            Mono.just(new MpiClient.MpiResponse(DNI, List.of(estPosta(), est2), "db")));
        when(fhirClient.getSummary(anyString(), anyString())).thenReturn(
            Mono.just(new FhirClient.BundleFirmado(Map.of("resourceType", "Bundle"), null)));
        doNothing().when(auditClient).registrar(anyString(), anyString(), anyString(), anyBoolean(), any(), any());

        perform(get("/api/v1/pacientes/{dni}/historia", DNI))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.establecimientos", hasSize(2)));

        verify(auditClient, times(2)).registrar(anyString(), anyString(), anyString(), anyBoolean(), any(), any());
    }
}
