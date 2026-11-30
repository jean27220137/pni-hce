package pe.edu.unsch.pnihce.commons.firma;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.util.Base64;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.security.auth.x500.X500Principal;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Security;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests del {@link VerificadorLocal}: cada rama del contrato queda cubierta.
 * Las CAs y certificados son sintéticos (BouncyCastle) para que los tests no dependan
 * de la ejecución previa de gen-ca.sh.
 */
class VerificadorLocalTest {

    private static KeyPair caKeyPair;
    private static X509Certificate caCert;

    private static KeyPair medicoKeyPair;
    private static X509Certificate medicoCert;

    private static KeyPair otraCaKeyPair;
    private static X509Certificate certFirmadoPorOtraCa;

    private static X509Certificate medicoCertExpirado;

    @BeforeAll
    static void setupPki() throws Exception {
        Security.addProvider(new BouncyCastleProvider());

        caKeyPair = rsa(2048);
        caCert = emitirCaRaiz(caKeyPair, "CN=PNI-HCE Test CA, O=Test, C=PE", 10);

        medicoKeyPair = rsa(2048);
        medicoCert = emitirCertificadoMedico(
                caKeyPair, caCert,
                medicoKeyPair,
                "CN=Juan Perez Test, O=Posta Test, OU=Medico, serialNumber=CMP:12345, UID=DNI:71234567, C=PE",
                2);

        otraCaKeyPair = rsa(2048);
        X509Certificate otraCa = emitirCaRaiz(otraCaKeyPair, "CN=Otra CA, O=Otra, C=PE", 5);
        KeyPair impostorKp = rsa(2048);
        certFirmadoPorOtraCa = emitirCertificadoMedico(
                otraCaKeyPair, otraCa,
                impostorKp,
                "CN=Impostor, O=Falso, OU=Medico, C=PE",
                2);

        KeyPair expiradoKp = rsa(2048);
        medicoCertExpirado = emitirCertificadoExpirado(
                caKeyPair, caCert, expiradoKp,
                "CN=Dr Expirado, O=Posta, OU=Medico, serialNumber=CMP:99999, UID=DNI:00000000, C=PE");
    }

    @Test
    @DisplayName("JWS firmado por un médico con certificado de la CA de confianza → válido")
    void jwsValido() {
        String jws = firmar("{\"resourceType\":\"Bundle\",\"id\":\"bundle-1\"}", medicoKeyPair.getPrivate(), medicoCert);

        var r = new VerificadorLocal(List.of(caCert)).verificar(jws);

        assertThat(r.valida()).as("motivo: %s", r.motivo()).isTrue();
        assertThat(r.firmanteNombre()).isEqualTo("Juan Perez Test");
        assertThat(r.firmanteCmp()).isEqualTo("12345");
        assertThat(r.firmanteDni()).isEqualTo("71234567");
        assertThat(r.firmanteEstablecimiento()).isEqualTo("Posta Test");
    }

    @Test
    @DisplayName("JWS alterado tras firmar → inválido")
    void jwsAlterado() {
        String jws = firmar("{\"resourceType\":\"Bundle\"}", medicoKeyPair.getPrivate(), medicoCert);
        // Modificamos la signature cambiando 1 carácter
        String tampered = jws.substring(0, jws.length() - 2) + "AB";

        var r = new VerificadorLocal(List.of(caCert)).verificar(tampered);

        assertThat(r.valida()).isFalse();
    }

    @Test
    @DisplayName("Certificado firmado por otra CA → inválido")
    void certificadoDeCaDesconocida() {
        String jws = firmar("{\"resourceType\":\"Bundle\"}", otraCaKeyPair.getPrivate(), certFirmadoPorOtraCa);

        var r = new VerificadorLocal(List.of(caCert)).verificar(jws);

        assertThat(r.valida()).isFalse();
        assertThat(r.motivo()).containsIgnoringCase("CA");
    }

    @Test
    @DisplayName("Certificado expirado → inválido")
    void certificadoExpirado() throws Exception {
        KeyPair expKp = rsa(2048);
        String jws = firmar("{\"resourceType\":\"Bundle\"}", expKp.getPrivate(), medicoCertExpirado);

        var r = new VerificadorLocal(List.of(caCert)).verificar(jws);

        assertThat(r.valida()).isFalse();
        assertThat(r.motivo()).containsIgnoringCase("expirado");
    }

    @Test
    @DisplayName("JWS vacío o nulo → inválido con motivo claro")
    void jwsVacio() {
        var verif = new VerificadorLocal(List.of(caCert));

        assertThat(verif.verificar("").valida()).isFalse();
        assertThat(verif.verificar(null).valida()).isFalse();
    }

    // ---------------- utilidades ----------------

    private static String firmar(String payload, PrivateKey pk, X509Certificate cert) {
        try {
            JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                    .type(new JOSEObjectType("JWS"))
                    .x509CertChain(List.of(Base64.encode(cert.getEncoded())))
                    .build();
            JWSObject j = new JWSObject(header, new Payload(payload));
            j.sign(new RSASSASigner(pk));
            return j.serialize();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static KeyPair rsa(int bits) throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(bits);
        return kpg.generateKeyPair();
    }

    private static X509Certificate emitirCaRaiz(KeyPair kp, String subject, int anios) throws Exception {
        X500Name name = new X500Name(subject);
        Instant now = Instant.now();
        X509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
                name,
                BigInteger.valueOf(System.currentTimeMillis()),
                Date.from(now.minus(1, ChronoUnit.DAYS)),
                Date.from(now.plus(anios * 365L, ChronoUnit.DAYS)),
                name,
                kp.getPublic());
        builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(true));
        builder.addExtension(Extension.keyUsage, true, new KeyUsage(KeyUsage.keyCertSign | KeyUsage.cRLSign));
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").build(kp.getPrivate());
        return new JcaX509CertificateConverter().setProvider("BC").getCertificate(builder.build(signer));
    }

    private static X509Certificate emitirCertificadoMedico(KeyPair caKp, X509Certificate caCert,
                                                           KeyPair sujetoKp, String subject, int anios) throws Exception {
        Instant now = Instant.now();
        X509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
                caCert,
                BigInteger.valueOf(System.nanoTime()),
                Date.from(now.minus(1, ChronoUnit.DAYS)),
                Date.from(now.plus(anios * 365L, ChronoUnit.DAYS)),
                new X500Principal(subject),
                sujetoKp.getPublic());
        builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(false));
        builder.addExtension(Extension.keyUsage, true,
                new KeyUsage(KeyUsage.digitalSignature | KeyUsage.nonRepudiation));
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").build(caKp.getPrivate());
        return new JcaX509CertificateConverter().setProvider("BC").getCertificate(builder.build(signer));
    }

    private static X509Certificate emitirCertificadoExpirado(KeyPair caKp, X509Certificate caCert,
                                                             KeyPair sujetoKp, String subject) throws Exception {
        Instant now = Instant.now();
        X509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
                caCert,
                BigInteger.valueOf(System.nanoTime()),
                Date.from(now.minus(365, ChronoUnit.DAYS)),
                Date.from(now.minus(1, ChronoUnit.DAYS)),
                new X500Principal(subject),
                sujetoKp.getPublic());
        builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(false));
        builder.addExtension(Extension.keyUsage, true,
                new KeyUsage(KeyUsage.digitalSignature | KeyUsage.nonRepudiation));
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").build(caKp.getPrivate());
        return new JcaX509CertificateConverter().setProvider("BC").getCertificate(builder.build(signer));
    }
}
