package pe.edu.unsch.pnihce.commons.firma;

import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.util.Base64;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.x500.AttributeTypeAndValue;
import org.bouncycastle.asn1.x500.RDN;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x500.style.BCStyle;
import org.bouncycastle.asn1.x500.style.IETFUtils;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.CertPath;
import java.security.cert.CertPathValidator;
import java.security.cert.CertificateFactory;
import java.security.cert.PKIXParameters;
import java.security.cert.TrustAnchor;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Verificador JWS para el prototipo (ADR-0010).
 *
 * <p>Valida:
 * <ol>
 *   <li>Que el JWS tenga una cadena x5c en el header.</li>
 *   <li>Que el certificado del firmante esté firmado por una CA de confianza.</li>
 *   <li>Que el certificado no esté expirado al momento de la verificación.</li>
 *   <li>Que la firma RS256 del payload corresponda a la llave pública del certificado.</li>
 * </ol>
 *
 * <p>No valida CRL/OCSP (fuera de alcance del prototipo, se añade con Firma Perú en producción).
 */
public final class VerificadorLocal implements VerificadorFirma {

    private static final Pattern CMP_PATTERN  = Pattern.compile("CMP:([0-9]+)");
    private static final Pattern DNI_PATTERN  = Pattern.compile("DNI:([0-9]+)");

    private final Set<TrustAnchor> trustAnchors;

    public VerificadorLocal(List<X509Certificate> cadenaCA) {
        this.trustAnchors = Set.copyOf(
                cadenaCA.stream().map(c -> new TrustAnchor(c, null)).toList()
        );
    }

    @Override
    public ResultadoVerificacion verificar(String jwsCompacto) {
        if (jwsCompacto == null || jwsCompacto.isBlank()) {
            return ResultadoVerificacion.invalida("JWS vacío");
        }

        JWSObject jws;
        try {
            jws = JWSObject.parse(jwsCompacto);
        } catch (ParseException e) {
            return ResultadoVerificacion.invalida("Formato JWS inválido");
        }

        List<Base64> x5c = jws.getHeader().getX509CertChain();
        if (x5c == null || x5c.isEmpty()) {
            return ResultadoVerificacion.invalida("Falta cadena x5c en el header");
        }

        X509Certificate certFirmante;
        try {
            byte[] der = x5c.get(0).decode();
            certFirmante = (X509Certificate) CertificateFactory.getInstance("X.509")
                    .generateCertificate(new java.io.ByteArrayInputStream(der));
        } catch (Exception e) {
            return ResultadoVerificacion.invalida("Certificado x5c ilegible");
        }

        // 1. Vigencia temporal
        try {
            certFirmante.checkValidity(new Date());
        } catch (Exception e) {
            return ResultadoVerificacion.invalida("Certificado expirado o aún no vigente");
        }

        // 2. Cadena de confianza (firmado por CA conocida)
        try {
            CertPath certPath = CertificateFactory.getInstance("X.509")
                    .generateCertPath(List.of(certFirmante));
            PKIXParameters params = new PKIXParameters(trustAnchors);
            params.setRevocationEnabled(false);
            CertPathValidator.getInstance("PKIX").validate(certPath, params);
        } catch (Exception e) {
            return ResultadoVerificacion.invalida("Certificado no emitido por una CA de confianza: " + e.getMessage());
        }

        // 3. Firma criptográfica
        try {
            RSAPublicKey rsa = (RSAPublicKey) certFirmante.getPublicKey();
            if (!jws.verify(new RSASSAVerifier(rsa))) {
                return ResultadoVerificacion.invalida("Firma RS256 no coincide con la llave pública del certificado");
            }
        } catch (Exception e) {
            return ResultadoVerificacion.invalida("Error al verificar la firma: " + e.getMessage());
        }

        // 4. Extracción de datos del firmante (BC entiende todos los OIDs, incl. serialNumber/UID)
        X500Name bcSubject = X500Name.getInstance(certFirmante.getSubjectX500Principal().getEncoded());
        String nombre  = valorRdn(bcSubject, BCStyle.CN);
        String serial  = valorRdn(bcSubject, BCStyle.SERIALNUMBER);
        String uid     = valorRdn(bcSubject, BCStyle.UID);
        String establecimiento = valorRdn(bcSubject, BCStyle.O);
        String cmp = extraerNumero(CMP_PATTERN, serial);
        String dni = extraerNumero(DNI_PATTERN, uid);

        return new ResultadoVerificacion(
                true,
                "OK",
                nombre,
                cmp,
                dni,
                establecimiento,
                Instant.now(),
                certFirmante.getNotAfter().toInstant(),
                certFirmante.getSerialNumber().toString()
        );
    }

    // ------- helpers -----------------------------------------------------------------

    private static String valorRdn(X500Name name, ASN1ObjectIdentifier oid) {
        RDN[] rdns = name.getRDNs(oid);
        if (rdns == null || rdns.length == 0) return null;
        AttributeTypeAndValue[] atvs = rdns[0].getTypesAndValues();
        if (atvs == null || atvs.length == 0) return null;
        return IETFUtils.valueToString(atvs[0].getValue());
    }

    private static String extraerNumero(Pattern pattern, String texto) {
        if (texto == null) return null;
        Matcher m = pattern.matcher(texto);
        return m.find() ? m.group(1) : texto;   // si no tiene prefijo CMP:/DNI:, devuelve el valor crudo
    }

    // ------- factoría para cargar CAs desde PEM --------------------------------------

    public static VerificadorLocal cargandoDesde(Path caPemFile) {
        try (InputStream in = Files.newInputStream(caPemFile)) {
            X509Certificate ca = (X509Certificate)
                    CertificateFactory.getInstance("X.509").generateCertificate(in);
            return new VerificadorLocal(List.of(ca));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo cargar la CA de confianza desde " + caPemFile, e);
        }
    }
}
