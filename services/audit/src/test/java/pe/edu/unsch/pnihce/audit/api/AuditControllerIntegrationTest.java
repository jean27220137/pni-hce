package pe.edu.unsch.pnihce.audit.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import pe.edu.unsch.pnihce.audit.TestcontainersConfiguration;
import pe.edu.unsch.pnihce.audit.repository.AccesoRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuditControllerIntegrationTest {

    private static final RequestPostProcessor MEDICO = jwt()
        .jwt(j -> j.claim("preferred_username", "medico-test"))
        .authorities(new SimpleGrantedAuthority("ROLE_MEDICO"));

    @Autowired MockMvc mvc;
    @Autowired AccesoRepository repo;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        // TRUNCATE bypasses the row-level immutability trigger (AUD-RF-05)
        // and clears all partitions atomically
        jdbc.execute("TRUNCATE TABLE audit.acceso");
    }

    // AUD-RF-01: registro correcto → 201 sin cuerpo
    @Test
    void registrar_accesoCorrecto_devuelve201() throws Exception {
        mvc.perform(post("/api/v1/audit/accesos").with(MEDICO).contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "dniMasked": "7***567",
                      "renipressConsultado": "POSTA0001",
                      "operacion": "CONSULTA_HISTORIA",
                      "exitoso": true
                    }
                    """))
            .andExpect(status().isCreated());

        assertThat(repo.count()).isEqualTo(1);
    }

    // AUD-RF-01: usuario del body es ignorado; se usa el preferred_username del JWT
    @Test
    void registrar_usuarioDelBodyEsIgnorado_seUsaDelToken() throws Exception {
        mvc.perform(post("/api/v1/audit/accesos").with(MEDICO).contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "dniMasked": "7***567",
                      "usuario": "usuario-inyectado-del-body",
                      "renipressConsultado": "POSTA0001",
                      "operacion": "CONSULTA_HISTORIA",
                      "exitoso": true
                    }
                    """))
            .andExpect(status().isCreated());

        var acceso = repo.findAll().getFirst();
        assertThat(acceso.getUsuario()).isEqualTo("medico-test");
        assertThat(acceso.getUsuario()).isNotEqualTo("usuario-inyectado-del-body");
    }

    // AUD-RF-02: formato dniMasked inválido → 400
    @Test
    void registrar_dniMaskedInvalido_devuelve400() throws Exception {
        mvc.perform(post("/api/v1/audit/accesos").with(MEDICO).contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "dniMasked": "71234567",
                      "renipressConsultado": "POSTA0001",
                      "operacion": "CONSULTA_HISTORIA",
                      "exitoso": true
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.title").exists());
    }

    // AUD-RF-03: renipressConsultado vacío → 400
    @Test
    void registrar_sinRenipress_devuelve400() throws Exception {
        mvc.perform(post("/api/v1/audit/accesos").with(MEDICO).contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "dniMasked": "7***567",
                      "operacion": "CONSULTA_HISTORIA",
                      "exitoso": false
                    }
                    """))
            .andExpect(status().isBadRequest());
    }

    // AUD-RF-03: operacion vacía → 400
    @Test
    void registrar_sinOperacion_devuelve400() throws Exception {
        mvc.perform(post("/api/v1/audit/accesos").with(MEDICO).contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "dniMasked": "7***567",
                      "renipressConsultado": "POSTA0001",
                      "exitoso": true
                    }
                    """))
            .andExpect(status().isBadRequest());
    }

    // AUD-RF-04: creado_en es inmutable — el registro no se puede actualizar vía JPA
    @Test
    void registrar_creadoEnAsignadoAutomaticamente() throws Exception {
        mvc.perform(post("/api/v1/audit/accesos").with(MEDICO).contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "dniMasked": "7***567",
                      "renipressConsultado": "CLINI0001",
                      "operacion": "CONSULTA_HISTORIA",
                      "exitoso": false,
                      "detalle": "Adaptador no disponible"
                    }
                    """))
            .andExpect(status().isCreated());

        var acceso = repo.findAll().getFirst();
        assertThat(acceso.getCreadoEn()).isNotNull();
    }

    // AUD-RF-05: trigger DB rechaza UPDATE en audit.acceso
    @Test
    void acceso_esInmutable_updateFalla() throws Exception {
        mvc.perform(post("/api/v1/audit/accesos").with(MEDICO).contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "dniMasked": "7***567",
                      "renipressConsultado": "POSTA0001",
                      "operacion": "CONSULTA_HISTORIA",
                      "exitoso": true
                    }
                    """))
            .andExpect(status().isCreated());

        var id = repo.findAll().getFirst().getId();
        assertThatThrownBy(() ->
            jdbc.execute("UPDATE audit.acceso SET operacion='HACK' WHERE id='" + id + "'"))
            .isInstanceOf(Exception.class)
            .hasMessageContaining("inmutables");
    }

    // AUD-RNF-02: registros de diferentes meses van a particiones diferentes
    @Test
    void acceso_particionPorMes_diferentesParticiones() throws Exception {
        // Mes 2026-11 → acceso_2026_11
        jdbc.execute("""
            INSERT INTO audit.acceso
              (id, dni_masked, renipress_consultado, operacion, exitoso, creado_en)
            VALUES
              (gen_random_uuid(), '7***567', 'POSTA0001', 'CONSULTA_HISTORIA', true,
               '2026-11-15 10:00:00+00')
        """);

        // Mes 2026-12 → acceso_2026_12
        jdbc.execute("""
            INSERT INTO audit.acceso
              (id, dni_masked, renipress_consultado, operacion, exitoso, creado_en)
            VALUES
              (gen_random_uuid(), '7***567', 'POSTA0001', 'CONSULTA_HISTORIA', true,
               '2026-12-15 10:00:00+00')
        """);

        // Verificar que cada partición tiene exactamente 1 registro
        Long nov = jdbc.queryForObject(
            "SELECT count(*) FROM audit.acceso_2026_11", Long.class);
        Long dec = jdbc.queryForObject(
            "SELECT count(*) FROM audit.acceso_2026_12", Long.class);

        assertThat(nov).isEqualTo(1L);
        assertThat(dec).isEqualTo(1L);
        assertThat(repo.count()).isEqualTo(2L);
    }
}
