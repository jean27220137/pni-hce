# commons-firma

Librería Java 21 para firma y verificación de documentos clínicos (Bundles FHIR)
mediante **JWS RS256** (ADR-0010).

## Clases principales

| Clase | Responsabilidad |
|---|---|
| `VerificadorFirma` | Interfaz única. Sin dependencia de la implementación. |
| `VerificadorLocal` | Impl para el prototipo: valida contra CA propia. |
| `FirmadorJws` | Construye JWS compacto RS256 con la cadena `x5c` embebida. |
| `ResultadoVerificacion` | Record inmutable con el estado y los datos del firmante. |

## Uso típico

### Firmar (en los simuladores de establecimientos)

```java
var privateKey  = FirmadorJws.cargarLlavePrivadaPem(Path.of("/pki/medico_cmp_12345.key.pem"));
var certificado = FirmadorJws.cargarCertificadoPem(Path.of("/pki/medico_cmp_12345.cert.pem"));
var firmador = new FirmadorJws(privateKey, certificado);
String jws = firmador.firmar(bundleFhirJson);
```

### Verificar (en el Gateway)

```java
VerificadorFirma verif = VerificadorLocal.cargandoDesde(Path.of("/pki/ca.cert.pem"));
ResultadoVerificacion r = verif.verificar(jws);
if (!r.valida()) {
    throw new FirmaInvalidaException(r.motivo());
}
// r.firmanteNombre(), r.firmanteCmp(), r.firmanteDni()...
```

## Instalar en local

```bash
cd commons/firma
mvn clean install
```

Los microservicios que la consumen declaran:

```xml
<dependency>
    <groupId>pe.edu.unsch.pnihce.commons</groupId>
    <artifactId>firma</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

## Tests

5 tests cubren todas las ramas (firma válida, alterada, CA desconocida, cert expirado, JWS vacío):

```bash
mvn test
```

## Camino a producción

Reemplazar `VerificadorLocal` por `VerificadorFirmaPeru` (cliente HTTP al
Validador Firma Perú de RENIEC). La interfaz `VerificadorFirma` no cambia,
por lo que los microservicios no requieren refactor.
