package pe.edu.unsch.pnihce.consent.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * CONS-RNF-01: seudonimiza el DNI con HMAC-SHA256(DNI, pepper).
 * SHA-256 sin clave es reversible por fuerza bruta en el espacio de 10^8 DNIs peruanos;
 * el pepper elimina este vector de ataque.
 */
@Component
public class DniHasher {

    private final SecretKeySpec secretKey;

    public DniHasher(@Value("${app.consent.dni-pepper}") String pepper) {
        this.secretKey = new SecretKeySpec(
            pepper.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String hash(String dni) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(secretKey);
            byte[] digest = mac.doFinal(dni.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HMAC-SHA256 no disponible", e);
        }
    }
}
