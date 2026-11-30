# ADR-0009: Despliegue del prototipo en Azure Container Apps

- **Estado:** Aceptado
- **Fecha:** 2026-11-29

## Contexto

La rúbrica del curso exige desplegar el sistema en una nube pública con dominio propio, DNS/CDN y evidencia de **microservicios independientes**. El estudiante dispone de:

- **Azure for Students**: crédito de US$100 por 12 meses, sin tarjeta de crédito.
- **Dominio propio** adquirido (~US$2/año en registrador económico).
- **Ventana de uso real**: ~1 semana (demo + sustentación), luego se apaga.

## Decisión

Desplegar el prototipo en **Azure Container Apps**, un servicio PaaS gestionado donde **cada microservicio es una Container App independiente** (contenedor Docker con URL propia, escalado individual, logs y métricas separadas). La arquitectura queda:

```
Cloudflare (pnihce.xyz)
        ↓
┌─────────────────────────────────────────────────┐
│ Azure Container Apps Environment                │
│   ├── gateway-app      (Container App)          │
│   ├── mpi-app          (Container App)          │
│   ├── audit-app        (Container App)          │
│   └── consent-app      (Container App)          │
├─────────────────────────────────────────────────┤
│ Static Web App (Angular, gratis)                │
│ PostgreSQL Flexible Server (B1ms)               │
│ Azure Cache for Redis (Basic C0)                │
│ Azure Container Registry (Basic)                │
└─────────────────────────────────────────────────┘
```

### Costos estimados (1 semana prorrateado)

| Recurso | Costo mensual | 1 semana |
|---|---|---|
| 4 × Container Apps (0.25 vCPU, 0.5 GB) | ~$30 | ~$8 |
| PostgreSQL Flexible B1ms | ~$12 | ~$3 |
| Cache for Redis Basic C0 | ~$17 | ~$4 |
| Static Web App | $0 | $0 |
| Container Registry Basic | ~$5 | ~$2 |
| **Total** | | **~$17 USD** |

Queda **~$83 USD de margen** del crédito para pruebas, errores y eventual extensión.

## Alternativas descartadas

- **VM única con Docker Compose** (AWS EC2 u Oracle Cloud): el profesor pide ver microservicios *desplegados de forma independiente*; meterlos todos en una VM es un monolito distribuido.
- **AWS Free Tier (t3.micro)**: 1 GB RAM es insuficiente para 4 servicios Java + Postgres + Redis; además el crédito Free Tier expira a los 12 meses y no viene con dominio incluido.
- **Oracle Cloud Free Tier ARM**: capacidad agotada frecuentemente en regiones latinoamericanas (ya se intentó en otro curso con fallos reiterados).
- **Azure Kubernetes Service (AKS)**: costo mínimo ~US$70/mes solo por el cluster, excesivo para el piloto.
- **Render.com**: arquitectura adecuada pero los *cold starts* (30–60 s al primer request tras inactividad) se ven mal en una demo en vivo.

## Consecuencias

### Positivas
- (+) Cada microservicio tiene URL, logs y métricas propios → evidencia directa para la rúbrica (criterios 3, 4, 8).
- (+) Escalado horizontal por servicio demostrable en vivo.
- (+) Escala a cero cuando no hay tráfico → el gasto cae si se olvida apagar.
- (+) Compatible con el `Dockerfile` existente de cada servicio; no requiere refactor de código.
- (+) PostgreSQL managed soporta réplicas de lectura (criterio 9, escalabilidad de BD).

### Negativas
- (−) Dependencia de un proveedor específico; migrar a otra nube requiere rehacer manifiestos.
- (−) El crédito de Student expira en 12 meses; para uso real posterior habría que migrar o pagar.
- (−) La latencia desde Ayacucho a Brazil South es ~70 ms (aceptable para el piloto).

### Mitigaciones
- Al cerrar la sustentación: eliminar el *Resource Group* completo → gasto $0.
- El `Dockerfile` y el pipeline de Jenkins producen imágenes estándar; migrar a AKS, EKS o GKE es solo cambiar el orquestador.
