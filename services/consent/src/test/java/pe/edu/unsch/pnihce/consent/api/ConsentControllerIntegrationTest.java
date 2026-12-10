package pe.edu.unsch.pnihce.consent.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import pe.edu.unsch.pnihce.consent.TestcontainersConfiguration;
import pe.edu.unsch.pnihce.consent.api.dto.ConsentimientoResponse;
import pe.edu.unsch.pnihce.consent.repository.ConsentimientoRepository;
import pe.edu.unsch.pnihce.consent.util.DniHasher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ConsentControllerIntegrationTest {

    private static final RequestPostProcessor MEDICO =
            jwt().authorities(new SimpleGrantedAuthority("ROLE_MEDICO"));

    @Autowired MockMvc mvc;
    @Autowired ConsentimientoRepository repo;
    @Autowired DniHasher dniHasher;
    @Autowired RedisTemplate<String, Object> redisTemplate;
    @Autowired RedisConnectionFactory redisConnectionFactory;

    private static final String DNI = "71234567";
    private static final String CACHE_KEY = "consent:hash:";

    @BeforeEach
    void setUp() {
        repo.deleteAll();
        try (var conn = redisConnectionFactory.getConnection()) {
            conn.serverCommands().flushAll();
        }
    }

    // CONS-RF-01: consulta DNI sin consentimiento → 404
    @Test
    void consultar_sinConsentimiento_devuelve404() throws Exception {
        mvc.perform(get("/api/v1/consent/pacientes/" + DNI).with(MEDICO))
            .andExpect(status().isNotFound());
    }

    // CONS-RF-02: registrar nuevo consentimiento → 201
    @Test
    void registrar_nuevo_devuelve201() throws Exception {
        mvc.perform(put("/api/v1/consent/pacientes/" + DNI).with(MEDICO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"GRANTED\",\"establecimientoOrigen\":\"POSTA0001\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.estado").value("GRANTED"));
    }

    // CONS-RF-02: actualizar consentimiento existente → 200
    @Test
    void registrar_actualizar_devuelve200() throws Exception {
        mvc.perform(put("/api/v1/consent/pacientes/" + DNI).with(MEDICO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"GRANTED\",\"establecimientoOrigen\":\"POSTA0001\"}"))
            .andExpect(status().isCreated());

        mvc.perform(put("/api/v1/consent/pacientes/" + DNI).with(MEDICO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"REVOKED\",\"establecimientoOrigen\":\"POSTA0001\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.estado").value("REVOKED"));
    }

    // CONS-RF-03: DNI inválido → 400 con ProblemDetail
    @Test
    void consultar_dniInvalido_devuelve400() throws Exception {
        mvc.perform(get("/api/v1/consent/pacientes/123").with(MEDICO))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.title").exists());
    }

    // CONS-RF-04: estado inválido → 400
    @Test
    void registrar_estadoInvalido_devuelve400() throws Exception {
        mvc.perform(put("/api/v1/consent/pacientes/" + DNI).with(MEDICO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"INVALIDO\"}"))
            .andExpect(status().isBadRequest());
    }

    // CONS-RF-05: el DNI nunca se persiste en claro (solo el HMAC-SHA256)
    @Test
    void registrar_persisteHmac_nuncaDniEnClaro() throws Exception {
        mvc.perform(put("/api/v1/consent/pacientes/" + DNI).with(MEDICO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"GRANTED\"}"))
            .andExpect(status().isCreated());

        var c = repo.findByDniHash(dniHasher.hash(DNI));
        assertThat(c).isPresent();
        assertThat(c.get().getDniHash()).isEqualTo(dniHasher.hash(DNI));
        assertThat(c.get().getDniHash()).doesNotContain(DNI);
    }

    // CONS-RNF-01: mismo DNI → mismo hash (determinista)
    @Test
    void hmac_mismoDni_mismoHash() {
        assertThat(dniHasher.hash(DNI)).isEqualTo(dniHasher.hash(DNI));
    }

    // CONS-RNF-01: hash HMAC distinto de SHA-256 puro (pepper cambia el resultado)
    @Test
    void hmac_noCoincideConSha256Plano() {
        String hmac = dniHasher.hash(DNI);
        String sha256Plain = "62dba3eb5b6336c066e8157a60e2a1f15bd7f1675c5b0b9525169951053977ff";
        assertThat(hmac).isNotEqualTo(sha256Plain);
    }

    // CONS-RNF-02: primera GET popula el caché
    @Test
    void consultar_primeraVez_populaCache() throws Exception {
        mvc.perform(put("/api/v1/consent/pacientes/" + DNI).with(MEDICO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"GRANTED\"}"))
            .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/consent/pacientes/" + DNI).with(MEDICO))
            .andExpect(status().isOk());

        String cacheKey = CACHE_KEY + dniHasher.hash(DNI);
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        assertThat(cached).isInstanceOf(ConsentimientoResponse.class);
    }

    // CONS-RNF-02: PUT invalida la caché
    @Test
    void registrar_put_invalidaCache() throws Exception {
        mvc.perform(put("/api/v1/consent/pacientes/" + DNI).with(MEDICO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"GRANTED\"}"))
            .andExpect(status().isCreated());

        // Primera GET → popula caché
        mvc.perform(get("/api/v1/consent/pacientes/" + DNI).with(MEDICO))
            .andExpect(status().isOk());

        String cacheKey = CACHE_KEY + dniHasher.hash(DNI);
        assertThat(redisTemplate.opsForValue().get(cacheKey)).isNotNull();

        // PUT → invalida caché
        mvc.perform(put("/api/v1/consent/pacientes/" + DNI).with(MEDICO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"REVOKED\"}"))
            .andExpect(status().isOk());

        assertThat(redisTemplate.opsForValue().get(cacheKey)).isNull();
    }
}
