# Jenkins + SonarQube (local) con deploy a Azure Container Apps

CI/CD self-hosted en Docker. Corre en la laptop, solo cuando se necesita. Costo: $0.

## Flujo completo

```
git push ──▶ GitHub (jean27220137/pni-hce)
                │
                ▼ Jenkins poll cada 5 min
        ┌───────────────────────┐
        │ Detectar cambios      │  (git diff: solo redespliega lo tocado)
        │ mvn verify + JaCoCo   │
        │ SonarQube scan        │
        │ Quality Gate ≥ 80%    │  ← si falla, STOP
        │ docker build + push   │
        │ az containerapp update│
        └───────────────────────┘
                │
                ▼
        Azure Container Apps (rg-pnihce)
```

## Requisitos
- Docker Desktop con al menos **4 GB de RAM asignados** (SonarQube ~2 GB, Jenkins ~1 GB).
- En Windows, SonarQube necesita este ajuste una vez por reinicio de Docker Desktop (PowerShell):
  ```powershell
  wsl -d docker-desktop sysctl -w vm.max_map_count=262144
  ```

## 1. Levantar
```bash
docker compose -f infra/ci/docker-compose.ci.yml up -d --build
```
- Jenkins: http://localhost:8080
- SonarQube: http://localhost:9001  (puerto 9001 por conflicto con otro container local)

## 2. Configurar SonarQube (una sola vez)
1. Entrar con `admin` / `admin` y cambiar la contraseña.
2. **My Account → Security → Generate Token** (tipo *Global Analysis Token*). Copiar.
3. **Quality Gates**: *Sonar way* o crear uno con cobertura ≥ 80% en código nuevo.

> Nota: SonarQube 10+ bloquea webhooks a direcciones privadas por SSRF protection,
> así que el `Jenkinsfile` usa **polling** (`waitForQualityGate credentialsId: 'sonar-token'`)
> en vez de webhook entrante. No hace falta configurar webhook en Sonar.

## 3. Configurar Jenkins (una sola vez)

### 3.1. Contraseña inicial y plugins
```bash
docker compose -f infra/ci/docker-compose.ci.yml exec jenkins \
  cat /var/jenkins_home/secrets/initialAdminPassword
```
Entrar a http://localhost:8080, pegar la contraseña, instalar los plugins sugeridos y crear el usuario administrador.

### 3.2. Registrar SonarQube como servidor
**Manage Jenkins → Credentials → System → Global → Add**
- Tipo: *Secret text*
- ID: `sonar-token`
- Secret: el token generado en SonarQube

**Manage Jenkins → System → SonarQube servers → Add**
- Name: `sonarqube` (debe coincidir con el `Jenkinsfile`)
- URL: `http://sonarqube:9000`
- Server authentication token: `sonar-token`

### 3.3. Registrar credenciales de Azure para el deploy

Se necesita un **Service Principal** (SP) con permisos sobre el resource group `rg-pnihce`. Si no existe, crearlo así (una vez):

```bash
SUB=$(az account show --query id -o tsv)
az ad sp create-for-rbac \
  --name sp-pnihce-jenkins \
  --role Contributor \
  --scopes "/subscriptions/$SUB/resourceGroups/rg-pnihce" \
  --years 1
```

Guarda los campos `appId`, `password` y `tenant` de la salida — **no se vuelven a mostrar**.

Luego en Jenkins (**Manage Jenkins → Credentials → System → Global → Add**), agregar **3 secretos tipo _Secret text_**:

| ID (exacto)         | Secret (valor)                            |
|---------------------|-------------------------------------------|
| `azure-sp-app-id`   | `appId` del SP                            |
| `azure-sp-password` | `password` del SP                         |
| `azure-tenant-id`   | `tenant` del SP                           |

El `Jenkinsfile` los lee con `withCredentials` en la etapa *Desplegar a Azure*.

### 3.4. Crear el pipeline multibranch
**New Item → Multibranch Pipeline → "pni-hce"**
- Branch source: GitHub, URL `https://github.com/jean27220137/pni-hce`
- Build configuration: *by Jenkinsfile*
- Scan triggers: cada 5 minutos

Jenkins detectará `main`, `develop` y `feature/*`. El Jenkinsfile:
- En `feature/*` y `develop`: build + tests + Sonar + QG (sin deploy)
- En `main`: lo anterior + **pide aprobación manual** para `az containerapp update`

## 4. Cómo funciona el "smart deploy"

El `Jenkinsfile` hace `git diff HEAD~1 HEAD --name-only` para detectar qué carpetas cambiaron, y despliega **solo** los componentes afectados. Mapeo:

| Carpeta en el commit | Componente Container App |
|---|---|
| `services/mpi/**`      | `mpi` |
| `services/audit/**`    | `audit` |
| `services/consent/**`  | `consent` |
| `services/gateway/**`  | `gateway` |
| `simulators/reniec/**` | `sim-reniec` |
| `simulators/cmp/**`    | `sim-cmp` |
| `simulators/posta/**`  | `sim-posta` |
| `simulators/clinica/**`| `sim-clinica` |
| `frontend/**`          | `frontend` |
| `commons/firma/**`     | **todo** (afecta a los 4 microservicios) |
| `README.md`, `docs/**` | nada |

Un push que solo cambia `README.md` → pipeline corre la etapa Checkout + Detectar cambios y termina OK sin build ni deploy.

## 5. Apagar
```bash
docker compose -f infra/ci/docker-compose.ci.yml down
```
Los datos (usuarios, jobs, historial de análisis) se conservan en volúmenes de Docker.

## Troubleshooting

- **Jenkins no puede hacer `docker build`**: verificar que `/var/run/docker.sock` esté montado y que el usuario `jenkins` esté en el grupo `docker` (ver `Dockerfile.jenkins`).
- **`az login` falla en el pipeline**: regenerar el SP con `az ad sp credential reset --id <appId>` y actualizar la credencial `azure-sp-password` en Jenkins.
- **Quality Gate colgado**: falta el webhook `jenkins` en SonarQube (paso 2.3).

## Cobertura
Cada servicio debe incluir el plugin **JaCoCo** en su `pom.xml`; sin él, SonarQube reporta 0% y el Quality Gate falla.
