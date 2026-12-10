package pe.edu.unsch.pnihce.gateway.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DniMaskTest {

    // GW-RF-06: formato X***YYY — 1 dígito inicial + *** + 3 últimos
    @Test
    void mask_dniValido_formatoCorrecto() {
        assertThat(DniMask.mask("71234567")).isEqualTo("7***567");
        assertThat(DniMask.mask("45678901")).isEqualTo("4***901");
        assertThat(DniMask.mask("00000001")).isEqualTo("0***001");
    }

    @Test
    void mask_dniCorto_devuelveAsteriscos() {
        assertThat(DniMask.mask("123")).isEqualTo("****");
        assertThat(DniMask.mask(null)).isEqualTo("****");
        assertThat(DniMask.mask("")).isEqualTo("****");
    }

    @Test
    void mask_nuncaExponeDigitosCentrales() {
        String masked = DniMask.mask("71234567");
        assertThat(masked).doesNotContain("123", "234", "345", "456");
    }
}
