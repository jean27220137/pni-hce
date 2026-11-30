package pe.edu.unsch.pnihce.commons.firma;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.util.Base64;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.List;

/**
 * Firmador JWS RS256 para Bundles FHIR (ADR-0010).
 *
 * <p>Construye un JWS compacto con el payload en Base64URL y adjunta la cadena de certificados
 * en el header {@code x5c}. El verificador podrá extraer el certificado del firmante sin
 * necesidad de una lookup externa.
 */
public final class FirmadorJws {

    private final PrivateKey privateKey;
    private final X509Certificate certificadoFirmante;

    public FirmadorJws(PrivateKey privateKey, X509Certificate certificadoFirmante) {
        this.privateKey = privateKey;
        this.certificadoFirmante = certificadoFirmante;
    }

    /**
     * Firma el contenido indicado y devuelve el JWS en formato compacto.
     *
     * @param payloadJson JSON serializado (ej. Bundle FHIR) que se va a firmar
     * @return cadena JWS compacta (3 partes separadas por '.')
     */
    public String firmar(String payloadJson) {
        try {
            JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                    .type(new JOSEObjectType("JWS"))
                    .x509CertChain(List.of(Base64.encode(certificadoFirmante.getEncoded())))
                    .contentType("application/fhir+json")
                    .build();

            JWSObject jws = new JWSObject(header, new Payload(payloadJson));
            jws.sign(new RSASSASigner(privateKey));
            return jws.serialize();
        } catch (Exception e) {
            throw new FirmaException("No se pudo firmar el payload", e);
        }
    }

    // -----------------------------------------------------------------
    // Helpers estáticos para cargar material criptográfico desde PEM
    // -----------------------------------------------------------------

    public static PrivateKey cargarLlavePrivadaPem(Path archivoPem) {
        try {
            String pem = Files.readString(archivoPem);
            String base64 = pem
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replace("-----BEGIN RSA PRIVATE KEY-----", "")
                    .replace("-----END RSA PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            byte[] der = java.util.Base64.getDecoder().decode(base64);
            PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(der);
            return KeyFactory.getInstance("RSA").generatePrivate(spec);
        } catch (Exception e) {
            throw new FirmaException("No se pudo cargar la llave privada: " + archivoPem, e);
        }
    }

    public static X509Certificate cargarCertificadoPem(Path archivoPem) {
        try (InputStream in = Files.newInputStream(archivoPem)) {
            return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
        } catch (IOException | java.security.cert.CertificateException e) {
            throw new FirmaException("No se pudo cargar el certificado: " + archivoPem, e);
        }
    }

    /** Excepción encapsulada para cualquier fallo del firmador. */
    public static final class FirmaException extends RuntimeException {
        public FirmaException(String msg, Throwable cause) { super(msg, cause); }
    }
}
