package pe.edu.unsch.pnihce.gateway.usuarios;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.edu.unsch.pnihce.commons.firma.VerificadorFirma;
import pe.edu.unsch.pnihce.gateway.client.AuditClient;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GW-RF-14..16: visibilidad por rol y RBAC para el módulo de usuarios.
 * Keycloak se simula con MockWebServer (configurado en UsuariosServiceKeycloakTest).
 * Aquí verificamos solo el RBAC de capa HTTP.
 */
@SpringBootTest
@AutoConfigureMockMvc
class UsuariosControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean UsuariosService usuariosService;
    @MockitoBean AuditClient auditClient;
    @MockitoBean VerificadorFirma verificadorFirma;

    private static final UsuariosPageResponse PAGINA_VACIA =
            new UsuariosPageResponse(List.of(), 0, 20, 0, 0);

    // GW-RF-14: ADMIN_PLATAFORMA tiene acceso
    @Test
    void listar_adminPlataforma_200() throws Exception {
        when(usuariosService.listar(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(Mono.just(PAGINA_VACIA));

        mvc.perform(get("/api/v1/usuarios")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN_PLATAFORMA"))))
            .andExpect(status().isOk());
    }

    // GW-RF-14: ADMIN_ESTABLECIMIENTO tiene acceso
    @Test
    void listar_adminEstablecimiento_200() throws Exception {
        when(usuariosService.listar(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(Mono.just(PAGINA_VACIA));

        mvc.perform(get("/api/v1/usuarios")
                .with(jwt()
                    .jwt(j -> j.claim("establecimiento", "POSTA0001"))
                    .authorities(new SimpleGrantedAuthority("ROLE_ADMIN_ESTABLECIMIENTO"))))
            .andExpect(status().isOk());
    }

    // GW-RF-14: MEDICO → 403
    @Test
    void listar_medico_403() throws Exception {
        mvc.perform(get("/api/v1/usuarios")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_MEDICO"))))
            .andExpect(status().isForbidden());
    }

    // GW-RF-14: sin autenticación → 401
    @Test
    void listar_sinAuth_401() throws Exception {
        mvc.perform(get("/api/v1/usuarios"))
            .andExpect(status().isUnauthorized());
    }

    // GW-RF-14: AUDITOR → 403
    @Test
    void listar_auditor_403() throws Exception {
        mvc.perform(get("/api/v1/usuarios")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AUDITOR"))))
            .andExpect(status().isForbidden());
    }

    // GW-RF-16: ADMIN_ESTABLECIMIENTO puede acceder al detalle
    @Test
    void obtener_adminEstablecimiento_200() throws Exception {
        var usuario = new UsuarioResponse("id1", "dr.perez", "Juan Pérez", "jperez@pnihce.pe",
                List.of("MEDICO"), "POSTA0001", "12345", "4***001", true, null);
        when(usuariosService.obtener(any(), eq("id1"))).thenReturn(Mono.just(usuario));

        mvc.perform(get("/api/v1/usuarios/id1")
                .with(jwt()
                    .jwt(j -> j.claim("establecimiento", "POSTA0001"))
                    .authorities(new SimpleGrantedAuthority("ROLE_ADMIN_ESTABLECIMIENTO"))))
            .andExpect(status().isOk());
    }
}
