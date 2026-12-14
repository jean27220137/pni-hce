package pe.edu.unsch.pnihce.mpi.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import pe.edu.unsch.pnihce.mpi.TestcontainersConfiguration;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de RBAC del MPI (ADR-0011). Usa el post-processor {@code jwt()} de
 * Spring Security que simula tokens OAuth2 válidos con los roles indicados.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class MpiSecurityTest {

    @Autowired MockMvc mvc;

    private static final String BODY = """
        {"dni":"71234567","codigoRenipress":"POSTA0001","idLocal":"HC","fechaAtencion":"2026-11-01"}
        """;

    private static RequestPostProcessor rol(String... roles) {
        SimpleGrantedAuthority[] auths = java.util.Arrays.stream(roles)
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                .toArray(SimpleGrantedAuthority[]::new);
        return jwt().authorities(auths);
    }

    @Test
    void sinToken_devuelve401() throws Exception {
        mvc.perform(get("/api/v1/mpi/establecimientos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/mpi/pacientes/71234567/establecimientos")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/mpi/vinculos")
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isUnauthorized());
    }

    @Test
    void auditor_noPuedeBuscarPaciente_403() throws Exception {
        mvc.perform(get("/api/v1/mpi/pacientes/71234567/establecimientos").with(rol("AUDITOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void auditor_noPuedeRegistrarVinculo_403() throws Exception {
        mvc.perform(put("/api/v1/mpi/vinculos").with(rol("AUDITOR"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void auditor_puedeVerEstablecimientos_200() throws Exception {
        mvc.perform(get("/api/v1/mpi/establecimientos").with(rol("AUDITOR")))
                .andExpect(status().isOk());
    }

    @Test
    void medico_puedeBuscarPaciente_200() throws Exception {
        mvc.perform(get("/api/v1/mpi/pacientes/71234567/establecimientos").with(rol("MEDICO")))
                .andExpect(status().isOk());
    }

    @Test
    void adminPlataforma_puedeHacerTodo() throws Exception {
        var admin = rol("ADMIN_PLATAFORMA");
        mvc.perform(get("/api/v1/mpi/establecimientos").with(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/mpi/pacientes/71234567/establecimientos").with(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/mpi/stats").with(admin)).andExpect(status().isOk());
    }
    @Test
    void servicio_pasaAutorizacionDeRegistroPeroNoPuedeBuscar() throws Exception {
        // NOEXISTE garantiza 422 (negocio) independientemente de los datos de migración
        String bodyInexistente = """
            {"dni":"71234567","codigoRenipress":"NOEXISTE","idLocal":"HC","fechaAtencion":"2026-11-01"}
            """;
        mvc.perform(put("/api/v1/mpi/vinculos").with(rol("SERVICIO"))
                .contentType(MediaType.APPLICATION_JSON).content(bodyInexistente))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/api/v1/mpi/pacientes/71234567/establecimientos").with(rol("SERVICIO")))
                .andExpect(status().isForbidden());
    }
}
