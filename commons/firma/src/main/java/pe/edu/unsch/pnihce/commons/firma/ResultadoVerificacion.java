package pe.edu.unsch.pnihce.commons.firma;

import java.time.Instant;

/**
 * Resultado inmutable de una verificación de firma JWS.
 * <p>
 * Si {@link #valida} es {@code true}, el payload es auténtico y los demás campos describen al firmante.
 * Si es {@code false}, {@link #motivo} explica por qué (firma alterada, cert expirado, CA desconocida, etc.).
 */
public record ResultadoVerificacion(
        boolean valida,
        String motivo,
        String firmanteNombre,
        String firmanteCmp,
        String firmanteDni,
        String firmanteEstablecimiento,
        Instant emitida,
        Instant certificadoValidoHasta,
        String certificadoSerial
) {

    public static ResultadoVerificacion invalida(String motivo) {
        return new ResultadoVerificacion(false, motivo, null, null, null, null, null, null, null);
    }
}
