# Metodología SDD aplicada a PNI-HCE

> **Spec-Driven Development** (desarrollo guiado por especificación): la especificación
> es el contrato entre el analista/cliente y el desarrollador, y todo el código y los tests
> deben poder trazarse hasta un requisito concreto del `SPEC.md`.

## 1. ¿Por qué SDD en este proyecto?

PNI-HCE es un sistema con **requisitos regulatorios** (Ley 29733 de Protección de Datos Personales, estándar HL7 FHIR) y **múltiples actores** (postas, hospitales, clínicas, MINSA). En ese contexto, "codear primero y documentar después" produce:

- Requisitos olvidados a mitad de implementación.
- Tests que validan lo que se hizo, no lo que se debía hacer.
- Incumplimiento silencioso de normativa.

SDD invierte el flujo: **primero se escribe el contrato, luego el test que lo verifica, y solo al final el código que lo cumple**.

## 2. Flujo aplicado (3 pasos)

```
┌─────────────┐     ┌──────────────┐     ┌──────────────┐
│  SPEC.md    │ ──▶ │ Test que     │ ──▶ │ Código que   │
│ requisitos  │     │ falla (red)  │     │ hace pasar   │
│ RF/RNF-xx   │     │              │     │ el test (gre)│
└─────────────┘     └──────────────┘     └──────────────┘
      ▲                                           │
      │                                           │
      └───────── si el código revela ─────────────┘
                 un hueco, se actualiza
                 el SPEC primero
```

### Reglas duras (CLAUDE.md)
1. **Leer el SPEC antes de tocar código.**
2. **Si el cambio no está en el SPEC, se actualiza el SPEC primero.**
3. **Cada requisito tiene mínimo un test que lo cubre.**

## 3. Ejemplo real: trazabilidad del RF-05 (caché Redis)

Tomemos un requisito del `services/mpi/SPEC.md`:

> **MPI-RF-05**: Cachear el resultado de la búsqueda en Redis por 10 minutos e
> invalidarlo al registrar una vinculación de ese DNI.

Y su criterio de aceptación:

> La segunda búsqueda del mismo DNI devuelve `"fuente": "cache"`.
> Tras un `PUT` del mismo DNI, la búsqueda siguiente devuelve `"fuente": "db"`.

### Paso 1 — El SPEC existe antes del código

Archivo: `services/mpi/SPEC.md` (línea 46, ya estaba antes del primer commit funcional del servicio).

### Paso 2 — El test que lo verifica

Archivo: `services/mpi/src/test/java/pe/edu/unsch/pnihce/mpi/MpiServiceCacheIT.java`

```java
@Test
@DisplayName("MPI-RF-05: segunda búsqueda viene de cache")
void segundaBusquedaDesdeCache() {
    mpiService.registrarVinculo(nuevo(DNI_DEMO, "POSTA0001", "HC-01", hoy()));

    var primera = mpiService.buscarPorDni(DNI_DEMO);
    var segunda = mpiService.buscarPorDni(DNI_DEMO);

    assertThat(primera.fuente()).isEqualTo("db");
    assertThat(segunda.fuente()).isEqualTo("cache");
}

@Test
@DisplayName("MPI-RF-05: PUT invalida el cache")
void putInvalidaCache() {
    mpiService.registrarVinculo(nuevo(DNI_DEMO, "POSTA0001", "HC-01", hoy()));
    mpiService.buscarPorDni(DNI_DEMO);                 // calienta cache

    mpiService.registrarVinculo(nuevo(DNI_DEMO, "CLINI0001", "HC-02", hoy()));
    var despues = mpiService.buscarPorDni(DNI_DEMO);   // debe volver a BD

    assertThat(despues.fuente()).isEqualTo("db");
}
```

### Paso 3 — El código que cumple el contrato

Archivo: `services/mpi/src/main/java/pe/edu/unsch/pnihce/mpi/service/MpiService.java`

```java
public VinculoPacienteResponse buscarPorDni(String dni) {
    String cacheKey = CACHE_PREFIX + dni;
    Object cached = redisTemplate.opsForValue().get(cacheKey);
    if (cached instanceof VinculoPacienteResponse resp) {
        return resp;    // ← "fuente":"cache" ya estaba grabado
    }
    // ... consulta BD, arma response con fuente="db", lo guarda en Redis
}

public boolean registrarVinculo(RegistrarVinculoRequest req) {
    // ... persiste en BD
    redisTemplate.delete(CACHE_PREFIX + req.dni());    // ← cumple invalidación
}
```

### Trazabilidad final

| Capa | Evidencia |
|---|---|
| Requisito | `services/mpi/SPEC.md` línea 46 (MPI-RF-05) |
| Criterio de aceptación | `services/mpi/SPEC.md` líneas 94-95 |
| Test que lo verifica | `MpiServiceCacheIT.segundaBusquedaDesdeCache`, `MpiServiceCacheIT.putInvalidaCache` |
| Código productivo | `MpiService.buscarPorDni`, `MpiService.registrarVinculo` |
| Verificación en CI | Jenkins ejecuta `mvn verify` → SonarQube exige cobertura mínima |
| Verificación en demo | Al buscar un DNI dos veces en el portal, el badge "Fuente" cambia de **BD** a **Cache** |

## 4. Mapa de requisitos ↔ tests (extracto)

| Requisito | SPEC | Test | Resultado |
|---|---|---|---|
| MPI-RF-01 | Registrar/actualizar vínculo idempotente | `MpiServiceIT.registroIdempotente` | ✅ |
| MPI-RF-02 | Buscar por DNI, orden descendente | `MpiServiceIT.buscarOrdenado` | ✅ |
| MPI-RF-03 | DNI 8 dígitos | `MpiControllerTest.dniInvalido400` | ✅ |
| MPI-RF-04 | Rechazar establecimiento inactivo | `MpiServiceIT.establecimientoInactivo` | ✅ |
| MPI-RF-05 | Caché Redis 10 min | `MpiServiceCacheIT.*` | ✅ |
| MPI-RF-06 | Lecturas en réplica | `MpiReadReplicaIT` | ⚠️ pendiente réplica real |
| MPI-RNF-02 | Stateless (N réplicas) | `MpiServiceIT.sinEstadoEntreInstancias` | ✅ |
| MPI-RNF-03 | Enmascarar DNI en logs | `MaskDniTest.mask` | ✅ |
| CON-RF-01 | Consentimiento idempotente | `ConsentControllerIT.idempotente` | ✅ |
| AUD-RF-01 | Registrar acceso | `AuditEventListenerIT.escribeAcceso` | ✅ |

> El mapa completo se actualiza automáticamente en SonarQube: cada `projectKey=pni-hce-<servicio>` reporta cobertura de líneas y ramas, y el Quality Gate bloquea el pipeline si baja del 70%.

## 5. ¿Qué pasa cuando un cambio no está en el SPEC?

Regla: **se actualiza el SPEC antes que el código.** Ejemplo real:

- Durante la integración con el simulador de la clínica, se detectó que el campo `ultimaAtencion` del DTO cacheado necesitaba ser `String` (no `LocalDate`) por problemas de serialización en Redis.
- **Flujo incorrecto (anti-SDD):** cambiar el DTO y seguir.
- **Flujo aplicado (SDD):**
  1. Se actualizó el SPEC (sección "4. API", ejemplo JSON) para dejar `"ultimaAtencion": "2026-11-10"` como string ISO.
  2. Se ajustó el test de contrato para esperar string.
  3. Recién después se modificó el `record VinculoPacienteResponse`.

El diff del SPEC queda en el `git log` como evidencia del cambio *decidido*, no como accidente.

## 6. Herramientas de soporte

| Herramienta | Rol |
|---|---|
| `SPEC.md` por servicio | Fuente de verdad de requisitos |
| JUnit 5 + Testcontainers | Tests que verifican los RF-xx contra una BD real |
| JaCoCo | Reporte de cobertura línea/rama |
| SonarQube | Enforce: cobertura mínima, bugs, vulnerabilidades, *code smells* |
| Jenkins | Automatiza build → test → Sonar → Quality Gate en cada push |
| Conventional Commits | `feat(mpi): RF-05 cache redis` — el commit cita el requisito |

## 7. Conclusión

SDD no es "escribir un documento" — es **invertir el flujo**: el contrato manda, el test lo codifica, y el código solo existe para satisfacerlo. En PNI-HCE eso se traduce en que **cualquier requisito de la rúbrica o de la normativa puede rastrearse hasta un test automatizado y una línea de código**, y que cada pull request pasa por un Quality Gate que falla si algo rompe esa cadena.
