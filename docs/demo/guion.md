# Guion de la demo de PNI-HCE

Duración prevista de 10 minutos. La demostración usa datos sintéticos y siete cuentas del portal. Abre perfiles de navegador separados para cada rol y deja las sesiones iniciadas antes de compartir pantalla.

## Cuentas del portal local

| Usuario | Contraseña local | Rol | Establecimiento |
| --- | --- | --- | --- |
| `dr.perez` | `medico123` | MEDICO | Posta San Juan Bautista |
| `dra.torres` | `medico123` | MEDICO | Clínica Santa María |
| `admin.posta` | `admin123` | ADMIN_ESTABLECIMIENTO | Posta |
| `admin.clinica` | `admin123` | ADMIN_ESTABLECIMIENTO | Clínica |
| `auditor` | `auditor123` | AUDITOR | Plataforma |
| `admin` | `admin123` | ADMIN_PLATAFORMA | Plataforma |
| `paciente.demo` | `paciente123` | PACIENTE | Paciente sintético `71234567` |

Las contraseñas de esta tabla son del entorno local. En Azure, configura credenciales propias del ambiente y entrega a cada participante solo su cuenta. `sim-mpi-client` es la cuenta técnica de los adaptadores.

## Pacientes de prueba

### Guion principal (pasos 1–10)

| DNI | Nombre | Establecimientos | Consentimiento inicial | Resultado esperado |
| --- | --- | --- | --- | --- |
| `71234567` | Juan Pérez Flores | Posta + Clínica | GRANTED ambos | Dos establecimientos, HTA/neumonía en Posta; lumbalgia/TAG en Clínica, firmas JWS válidas |
| `45678901` | María Torres Quispe | Posta | GRANTED | Historia DM2 con HbA1c LOINC. Caso para revocar consentimiento |
| `48900123` | Rosa Medina Huamán | Clínica | GRANTED | Historia de parto con procedimiento y DiagnosticReport |
| `70111222` | Lucía Ayala Sánchez | Posta | REVOKED | HTTP 403 hasta que `admin.posta` otorgue consentimiento |
| `60000001` | Pedro Ccente Quispe | Sin vínculos | Sin consentimiento | El buscador muestra el estado vacío |
| `60000002` | Gloria Sulca Mendoza | Reservado (alta demo) | Sin consentimiento | Aparece vínculo POSTA0001 tras registrar atención en el simulador |

### Pacientes adicionales (exploración libre y robustez)

| DNI | Nombre | Establecimiento | id local | Resumen clínico |
| --- | --- | --- | --- | --- |
| `72345678` | Carlos Flores Quispe | Posta | POSTA-HC-000984 | Asma J45.0, SpO₂ 94%, Salbutamol, vacuna neumococo |
| `73456789` | Ana Medina Palomino | Posta | POSTA-HC-000985 | Gestante 28 sem, anemia D50.9, Hb 10.2 g/dL, TDaP 2026 |
| `74567890` | Raúl Palomino Ccente | Clínica | CLINI-HC-000103 | Cardiopatía aterosclerótica I25.1, ECG con cambios isquémicos, Aspirina + Atorvastatina |
| `75678901` | Luis Cárdenas Sulca | Posta | POSTA-HC-000986 | EPOC J44.1, SpO₂ 90%, Bromuro de ipratropio |
| `76789012` | Sofía Huanca Ríos | Posta + Clínica | POSTA-HC-000987 / CLINI-HC-000104 | Acné L70.0 en Posta; extracción dental en Clínica, dos firmas JWS distintas |

### Médicos ficticios disponibles en el simulador CMP (uso en paso 10)

| CMP | DNI | Nombre | Especialidad |
| --- | --- | --- | --- |
| `12345` | `40000001` | Juan Pérez Flores | Medicina General |
| `67890` | `40000002` | María Torres Quispe | Pediatría |
| `33333` | `40000007` | Carlos Ramírez Huamán | Cirugía General |
| `55555` | `40000010` | Roberto Chávez Morales | Medicina Interna |
| `66666` | `40000011` | Carmen Quispe Palomino | Ginecología |
| `77777` | `40000012` | Miguel Huamán Flores | Pediatría |

## Demostración

| Paso | Acción | Resultado |
| --- | --- | --- |
| 1 | Con `dr.perez` y `dra.torres`, consulta la historia de `71234567` | Cada médico ve las dos fuentes, las firmas y diferentes secciones clínicas. |
| 2 | Con `dr.perez`, abre la historia de `70111222` | El Gateway responde HTTP 403 y el portal muestra «Consentimiento requerido». |
| 3 | Con `admin.posta`, otorga consentimiento a `70111222`. Vuelve a consultar con `dr.perez` | Aparece la historia de la Posta. |
| 4 | Con `admin.posta`, revoca el consentimiento de `45678901` y confirma. Abre su historia con `dr.perez` | La siguiente consulta recibe HTTP 403. |
| 5 | Detén el adaptador de la Clínica y vuelve a consultar `71234567` | La Clínica indica «Establecimiento no disponible» y la historia de la Posta sigue visible. Reinicia el adaptador. |
| 6 | Registra una atención de `60000002` en el simulador y búscalo desde el portal | El MPI devuelve un vínculo nuevo con `POSTA0001`. |
| 7 | Entra como `auditor`, abre Auditoría, localiza un acceso reciente y exporta CSV. Intenta abrir `/buscar` | La auditoría muestra el usuario, el DNI enmascarado y el estado. El acceso a la búsqueda se bloquea. |
| 8 | Con `paciente.demo`, abre Mis accesos | Aparecen las consultas de ambos médicos a su propia historia. |
| 9 | Con `admin`, presenta el tablero y la lista de establecimientos | Se ven los indicadores globales. Si ya tienes una corrida en Azure, presenta sus métricas junto al reporte k6. |
| 10 | Con `admin.posta` abre **Usuarios** → botón "Registrar médico" → ingresa DNI de un médico válido del simulador RENIEC y su CMP → completa email/contraseña → crea | El nuevo médico aparece en la tabla con estado habilitado. Cierra la ventana con la contraseña temporal. Luego intenta crear un usuario de otra clínica: recibe 403. |

## Preparar y repetir el ensayo

Sigue el arranque local de [Playwright](../../tests/e2e/README.md). Si ejecutas los adaptadores y el Gateway como procesos Java en el equipo, registra las URL FHIR `http://localhost:8091/fhir` y `http://localhost:8092/fhir` para `POSTA0001` y `CLINI0001` en la base MPI de dev. Los valores iniciales de Flyway usan DNS interno de Compose. Ejecuta los servicios MPI, Consent y Audit con el perfil `dev` y deja que Flyway termine.

Desde la raíz, en Bash o Git Bash:

```bash
bash scripts/demo-reset.sh
```

El script restaura los vínculos y cuatro consentimientos del guion, elimina la vinculación del alta anterior y limpia las entradas de caché de esos DNIs. Usa `--clear-audit` si también deseas vaciar la tabla de auditoría de la base local de desarrollo. El entorno de ensayo debe estar inactivo durante el reinicio de los datos, con el servicio de consentimiento iniciado. Si usas otro proyecto Compose de ensayo, define `PNIHCE_DEMO_COMPOSE_PROJECT` con un nombre que empiece por `pni-hce-demo-`.

### Simular una caída

Si el adaptador está en Compose:

```bash
docker compose -f infra/docker-compose.dev.yml stop clinica-adapter
# Consultar la historia de 71234567 en el portal.
docker compose -f infra/docker-compose.dev.yml start clinica-adapter
```

Si lo ejecutas como proceso Java, detén el proceso de la Clínica y vuelve a ejecutar el mismo comando de arranque después de mostrar el resultado.

En un entorno Azure dedicado a la demostración, identifica la revisión activa de `sim-clinica`. Si hay varias con tráfico, ensaya el escenario localmente o usa una app de demo con una sola revisión activa. [Referencia de Azure CLI](https://learn.microsoft.com/en-us/cli/azure/containerapp/revision).

```bash
az containerapp revision list -g rg-pnihce -n sim-clinica -o table
REVISION='<nombre de la revisión de la demo>'
az containerapp revision deactivate -g rg-pnihce -n sim-clinica --revision "$REVISION"
# Consultar la historia de 71234567 en el portal.
az containerapp revision activate -g rg-pnihce -n sim-clinica --revision "$REVISION"
```

### Alta automática en el MPI

```bash
TOKEN=$(curl -fsS 'http://localhost:8180/realms/pni-hce/protocol/openid-connect/token' \
  --data 'client_id=pnihce-portal&grant_type=password&username=dr.perez&password=medico123' |
  node -pe 'JSON.parse(require("node:fs").readFileSync(0,"utf8")).access_token')
curl --fail-with-body -X POST 'http://localhost:8091/atenciones' \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  --data '{"dni":"60000002"}'
```

Comprueba el vínculo por DNI en el buscador. La cuenta técnica tramita el registro en el Gateway. El caso de alta prueba la indexación en MPI.

## Evidencia para la defensa

Captura una historia con dos fuentes y firmas, la historia revocada, la consulta con un adaptador caído, la vinculación creada, la fila de auditoría con el usuario y la vista Mis accesos. Para la parte de rendimiento, adjunta los reportes de [k6](../../tests/load/README.md) y las métricas correspondientes. Las siete cuentas del portal sirven para la demostración funcional. Los 50 VUs de carga, hasta 300 de estrés y el pico de 10 → 200 → 10 son escenarios de k6.
