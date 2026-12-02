# ADR-0010: Arquitectura pluggable de firma digital

- **Estado:** Aceptado
- **Fecha:** 2026-11-30
- **Supersede:** parcialmente ADR-0005 (lo mantiene y extiende)

## Contexto

La Ley 30024 exige que la HCE esté refrendada con firma digital del profesional tratante. En un prototipo académico no tenemos certificados DNIe reales de RENIEC, pero la arquitectura debe permitir migrar a **Firma Perú** (plataforma oficial RENIEC/ONGEI) sin reescribir servicios.

La investigación operativa arrojó que:
- **Firma Perú (Agente)**: requiere DNIe físico con chip + lector por cada médico. No viable en prototipo.
- **Firma Perú (Validador)**: API gratuita pero solo valida firmas emitidas con certificados reales ECEP-RENIEC; no hay modo "sandbox" útil.
- **Herramientas alternativas**: AutoFirma, WSO2 Identity Server, DocuSign — ninguna aporta valor adicional sobre el estándar JWS puro.

## Decisión

Adoptar una **arquitectura con interfaz única** `VerificadorFirma` y dos implementaciones intercambiables:

```
                ┌──────────────────────────────┐
                │  Interface VerificadorFirma  │
                │  verificar(jws)              │
                │      → ResultadoVerificacion │
                └───────────────┬──────────────┘
                                │
              ┌─────────────────┴─────────────────┐
              ▼                                   ▼
   ┌──────────────────────┐           ┌──────────────────────────┐
   │ VerificadorLocal     │           │ VerificadorFirmaPeru     │
   │                      │           │                          │
   │ - CA propia OpenSSL  │           │ - API Validador RENIEC   │
   │ - Certs ficticios    │           │ - Certs reales DNIe      │
   │ - JWS RS256          │           │ - CAdES/XAdES → JWS      │
   │                      │           │                          │
   │ USO: prototipo       │           │ USO: producción          │
   └──────────────────────┘           └──────────────────────────┘
```

### Alcance del prototipo (`VerificadorLocal`)

- CA ficticia `PNI-HCE Development CA` generada con OpenSSL (`infra/pki/gen-ca.sh`).
- Certificados X.509 RS-2048 para médicos simulados (CMP ficticios).
- Librería `commons-firma` basada en **nimbus-jose-jwt** (estándar JOSE industrial).
- Formato: **JWS compacto RS256** adjunto en `Bundle.signature`.

### Evolución a producción (`VerificadorFirmaPeru`)

- Reemplaza `VerificadorLocal` por un cliente HTTP al Validador Firma Perú (`https://validadorsd.firmaperu.gob.pe/`).
- Sin cambios en los microservicios: el bean `VerificadorFirma` se cambia por configuración.
- Configuración controlada por `spring.profiles.active=prod` + `firma.proveedor=firma-peru`.

## Alternativas descartadas

- **Firmar directamente con Firma Perú en el prototipo**: imposible sin DNIe físico.
- **PKI pública real (Let's Encrypt / GlobalSign)**: estos emiten certificados TLS, no certificados de persona física para firma electrónica.
- **Usar PDF con firma visual simulada**: no cumple el estándar FHIR ni la Ley 30024.
- **Dejar firma como fuera de alcance**: la Ley 30024 es tan central al proyecto que omitirla rebaja el valor del prototipo.

## Consecuencias

### Positivas
- (+) Cumple la Ley 30024 **en espíritu y en tecnología** (JWS RS256 es el estándar que Firma Perú usa internamente).
- (+) Zero vendor lock-in: la interfaz permite incluso múltiples proveedores simultáneos.
- (+) Tests unitarios triviales con CA controlada (sin dependencias de red).
- (+) Sello verde "✓ Firmado por Dr. X (CMP 12345)" visible en el portal → diferenciador en la demo.

### Negativas
- (−) La CA propia no tiene validez legal: se declara explícitamente en el sello y en el informe.
- (−) El Validador Firma Perú requiere convenio formal con RENIEC para producción.

## Trazabilidad

- Requisito afectado: `MPI-RF-11` (verificar firma del Bundle recibido).
- Código: `commons-firma/` (librería), `services/gateway/.../firma/` (integración), `simulators/*/firma/` (emisión).
- Tests: `VerificadorLocalTest` (firma válida, expirada, CA desconocida, Bundle alterado).
