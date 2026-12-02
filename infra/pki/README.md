# PKI de desarrollo del prototipo PNI-HCE

Este directorio contiene lo necesario para generar la **Autoridad Certificadora
propia** y los certificados de médicos ficticios que firman los Bundles FHIR.

## Cómo generar

### En Linux / Mac / WSL

```bash
bash infra/pki/gen-ca.sh
```

### En Windows (PowerShell + Git for Windows)

Si tienes Git for Windows instalado, OpenSSL viene incluido:

```powershell
bash infra/pki/gen-ca.sh
```

O con WSL:

```powershell
wsl bash infra/pki/gen-ca.sh
```

## Salida (`infra/pki/out/`)

| Archivo | Contenido |
|---|---|
| `ca.cert.pem` | Certificado raíz de la CA (confiable para verificación) |
| `ca.key.pem` | Llave privada de la CA (**no subir a git**) |
| `medico_cmp_12345.cert.pem` | Certificado del Dr. Juan Pérez Flores (posta) |
| `medico_cmp_12345.key.pem` | Llave privada del Dr. Juan Pérez (**no subir a git**) |
| `medico_cmp_67890.*` | Dra. María Torres Quispe (clínica) |
| `medico_cmp_33333.*` | Dr. Carlos Ramírez Huamán (clínica) |

El `out/` está en `.gitignore`. La CA y los certificados son regenerables.

## Para producción

Se reemplaza por certificados emitidos por la **ECEP-RENIEC** y se integra con
el **Validador Firma Perú**. La interfaz `VerificadorFirma` del módulo
`commons-firma` permite el swap sin tocar los microservicios (ver ADR-0010).
