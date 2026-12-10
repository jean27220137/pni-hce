package pe.edu.unsch.pnihce.commons.privacidad;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DniPseudonimizadorTest {

    private final DniPseudonimizador ps = new DniPseudonimizador("test-pepper-123");

    @Test
    void mismoDni_mismoPseudónimo() {
        assertEquals(ps.pseudonimizar("12345678"), ps.pseudonimizar("12345678"));
    }

    @Test
    void diferenteDni_diferentePseudónimo() {
        assertNotEquals(ps.pseudonimizar("12345678"), ps.pseudonimizar("87654321"));
    }

    @Test
    void noEsSha256Puro() {
        // SHA-256("12345678") = ef797c8118f02dfb649607dd5d3f8c7623048c9c063d532cc95c5ed7a898a64f
        String sha256Puro = "ef797c8118f02dfb649607dd5d3f8c7623048c9c063d532cc95c5ed7a898a64f";
        assertNotEquals(sha256Puro, ps.pseudonimizar("12345678"));
    }

    @Test
    void longitudEs64Hex() {
        assertEquals(64, ps.pseudonimizar("12345678").length());
    }

    @Test
    void pepperVacioLanzaExcepcion() {
        assertThrows(IllegalArgumentException.class, () -> new DniPseudonimizador(""));
    }
}
