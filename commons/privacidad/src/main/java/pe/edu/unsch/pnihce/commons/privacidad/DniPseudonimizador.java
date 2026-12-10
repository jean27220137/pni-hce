package pe.edu.unsch.pnihce.commons.privacidad;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/**
 * Seudonimiza un DNI mediante HMAC-SHA256 con un pepper configurado por entorno.
 * Ley 29733: el DNI nunca se persiste en claro; el HMAC es suficiente para
 * correlacionar accesos del mismo paciente sin poder revertirlo con fuerza bruta
 * sobre los 10^8 DNIs posibles (a diferencia de SHA-256 puro).
 *
 * <p>Instanciar como @Bean en cada servicio que lo necesite, inyectando el pepper
 * desde la propiedad correspondiente (app.audit.dni-pepper / app.dni-pepper).</p>
 */
public final class DniPseudonimizador {

    private static final String ALGORITMO = "HmacSHA256";

    private final byte[] pepperBytes;

    public DniPseudonimizador(String pepper) {
        if (pepper == null || pepper.isBlank()) {
            throw new IllegalArgumentException("El pepper no puede estar vacío");
        }
        this.pepperBytes = pepper.getBytes(StandardCharsets.UTF_8);
    }

    public String pseudonimizar(String dni) {
        try {
            Mac mac = Mac.getInstance(ALGORITMO);
            mac.init(new SecretKeySpec(pepperBytes, ALGORITMO));
            byte[] hash = mac.doFinal(dni.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("Error al computar HMAC-SHA256 del DNI", e);
        }
    }
}
