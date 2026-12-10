// Pipeline de PNI-HCE
// - feature/* y develop: build, tests, cobertura, SonarQube y Quality Gate (NO deploy)
// - main: además, despliegue a Azure Container Apps con aprobación manual
// - Smart deploy: detecta qué carpetas cambiaron en el commit y despliega solo esos componentes

pipeline {
  agent any

  options {
    timestamps()
    buildDiscarder(logRotator(numToKeepStr: '10'))
    timeout(time: 45, unit: 'MINUTES')
  }

  triggers {
    // Sin URL pública no hay webhook de GitHub: Jenkins revisa el repo cada 5 minutos
    pollSCM('H/5 * * * *')
  }

  environment {
    // Infra Azure
    ACR_NAME  = 'acrpnihce9890'
    RG_NAME   = 'rg-pnihce'
    // AZURE_SUBSCRIPTION_ID y credenciales Azure se inyectan en withCredentials del stage Deploy.
    // IMAGE_TAG se setea dinámicamente en 'Checkout' con env.IMAGE_TAG.
    // No lo declaramos aquí porque el bloque 'environment' se evalúa en cada stage
    // y sobreescribiría el valor establecido en el script de Checkout.
  }

  stages {

    stage('Checkout') {
      steps {
        checkout scm
        script {
          env.IMAGE_TAG = sh(script: 'git rev-parse --short HEAD', returnStdout: true).trim()
          echo "Commit: ${env.IMAGE_TAG}"
          sh 'git log -1 --oneline'
        }
      }
    }

    stage('Detectar cambios') {
      steps {
        script {
          // Carpeta → componente desplegable
          def componentes = [
            'services/mpi'      : 'mpi',
            'services/audit'    : 'audit',
            'services/consent'  : 'consent',
            'services/gateway'  : 'gateway',
            'simulators/reniec' : 'sim-reniec',
            'simulators/cmp'    : 'sim-cmp',
            'simulators/posta'  : 'sim-posta',
            'simulators/clinica': 'sim-clinica',
            'frontend'          : 'frontend'
          ]

          // Comparar contra el commit de la última build EXITOSA (no contra HEAD~1),
          // así una re-ejecución sobre el mismo commit no vuelve a disparar el pipeline
          // y una build con 2 commits detecta todos los cambios acumulados.
          // Si no hay commit anterior (primera build de la rama), usamos solo el
          // último commit (git show HEAD) para no reconstruir todo el repo.
          def commitAnterior = env.GIT_PREVIOUS_SUCCESSFUL_COMMIT ?: ''
          def commitActual   = env.GIT_COMMIT ?: sh(script: 'git rev-parse HEAD', returnStdout: true).trim()
          echo "Commit actual:   ${commitActual}"
          echo "Commit anterior: ${commitAnterior ?: '(ninguno, primera build)'}"

          def archivos = []
          def primeraBuild = !commitAnterior
          if (commitAnterior == commitActual) {
            echo "Mismo commit que la última build exitosa; no hay cambios por procesar"
          } else if (primeraBuild) {
            echo "Primera build exitosa en esta rama: se consideran TODOS los componentes afectados"
          } else {
            archivos = sh(script: "git diff --name-only ${commitAnterior} ${commitActual}",
                          returnStdout: true).trim().split('\n') as List
            echo "Archivos modificados (${archivos.size()}): ${archivos.join(', ')}"
          }

          def afectados = [] as Set
          if (primeraBuild) {
            // En primera build de una rama, construimos los servicios principales
            // (microservicios Java + frontend). Los simuladores requieren PKI que
            // vive en .gitignore, así que solo se redesplegarán si un commit futuro
            // los toca explícitamente.
            componentes.each { ruta, comp ->
              if (!ruta.startsWith('simulators/')) {
                afectados << comp
              }
            }
          } else if (archivos && commitAnterior != commitActual) {
            // Cambios en commons/firma afectan a todos los consumidores
            if (archivos.any { it.startsWith('commons/firma/') }) {
              afectados.addAll(componentes.values())
            } else {
              componentes.each { ruta, comp ->
                if (archivos.any { it.startsWith(ruta + '/') }) {
                  afectados << comp
                }
              }
            }
          }

          env.COMPONENTES_AFECTADOS = afectados.join(',')
          def mavenPaths = componentes.findAll { ruta, comp ->
            (ruta.startsWith('services/') || ruta.startsWith('simulators/')) && afectados.contains(comp)
          }.collect { ruta, comp -> ruta }
          env.MAVEN_PATHS = mavenPaths.join(',')

          echo "Componentes afectados: ${env.COMPONENTES_AFECTADOS ?: '(ninguno)'}"
          echo "Paths Maven a buildear: ${env.MAVEN_PATHS ?: '(ninguno)'}"
        }
      }
    }

    stage('Build y tests') {
      when { expression { env.MAVEN_PATHS?.trim() || env.COMPONENTES_AFECTADOS?.contains('frontend') } }
      parallel {
        stage('Java (mvn verify)') {
          when { expression { env.MAVEN_PATHS?.trim() } }
          steps {
            script {
              // commons/privacidad y commons/firma son dependencias de microservicios.
              // Se instalan antes que los servicios para que sus jars estén en ~/.m2.
              dir('commons/privacidad') {
                sh 'mvn -B -ntp -DskipTests install'
              }
              dir('commons/firma') {
                sh 'mvn -B -ntp -DskipTests install'
              }
              env.MAVEN_PATHS.split(',').each { svc ->
                dir(svc) {
                  // verify = compila + tests unitarios e integración + reporte JaCoCo
                  sh 'mvn -B -ntp clean verify'
                }
              }
            }
          }
          post {
            always {
              junit allowEmptyResults: true, testResults: '**/target/surefire-reports/*.xml, **/target/failsafe-reports/*.xml'
            }
          }
        }
        stage('Frontend (npm build)') {
          when { expression { env.COMPONENTES_AFECTADOS?.split(',')?.contains('frontend') } }
          steps {
            dir('frontend') {
              // --legacy-peer-deps porque el lockfile mezcla versiones Angular 20/22;
              // production build genera dist/pni-hce-portal/browser (lo que consume el Dockerfile).
              sh 'npm ci --legacy-peer-deps || npm install --legacy-peer-deps'
              sh 'npm run test:coverage'
              sh 'npm run build -- --configuration production'
            }
          }
        }
      }
    }

    stage('Análisis SonarQube') {
      when { expression { env.MAVEN_PATHS?.trim() } }
      steps {
        script {
          env.MAVEN_PATHS.split(',').each { svc ->
            def nombre = svc.tokenize('/').last()
            dir(svc) {
              withSonarQubeEnv('sonarqube') {
                // Coordenadas completas del plugin: Maven no resuelve 'sonar:sonar'
                // como prefix corto si el plugin no está en el pom ni en settings.xml.
                // sonar.qualitygate.wait=true hace que Maven mismo espere al QG
                // (más confiable que el polling asíncrono de waitForQualityGate).
                sh """mvn -B -ntp org.sonarsource.scanner.maven:sonar-maven-plugin:5.1.0.4751:sonar \
                  -Dsonar.projectKey=pni-hce-${nombre} \
                  -Dsonar.projectName='PNI-HCE ${nombre}' \
                  -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml \
                  -Dsonar.qualitygate.wait=true \
                  -Dsonar.qualitygate.timeout=300"""
              }
            }
          }
        }
      }
    }

    stage('Análisis SonarQube Frontend') {
      when { expression { env.COMPONENTES_AFECTADOS?.split(',')?.contains('frontend') } }
      steps {
        dir('frontend') {
          withSonarQubeEnv('sonarqube') {
            // sonar-scanner lee sonar-project.properties; el lcov lo generó test:coverage.
            // SONAR_HOST_URL y SONAR_AUTH_TOKEN los inyecta withSonarQubeEnv.
            sh 'npx sonar-scanner'
          }
        }
      }
    }

    // El Quality Gate lo evalúa Maven mismo en el stage anterior (sonar.qualitygate.wait=true):
    // si el QG falla, 'mvn sonar:sonar' retorna error y el pipeline se detiene ahí.
    // No necesitamos un stage separado con waitForQualityGate (que tenía problemas de polling).

    stage('Desplegar a Azure') {
      // Importante: 'branch' directive puede no estar disponible en builds
      // disparados fuera de multibranch; usamos BRANCH_NAME explícito.
      when {
        expression {
          (env.BRANCH_NAME == 'main') && env.COMPONENTES_AFECTADOS?.trim()
        }
      }
      steps {
        input message: "¿Desplegar [${env.COMPONENTES_AFECTADOS}] a Azure Container Apps?", ok: 'Desplegar'
        withCredentials([
          string(credentialsId: 'azure-sp-app-id',       variable: 'AZURE_SP_APP_ID'),
          string(credentialsId: 'azure-sp-password',     variable: 'AZURE_SP_PASSWORD'),
          string(credentialsId: 'azure-tenant-id',       variable: 'AZURE_TENANT_ID'),
          string(credentialsId: 'azure-subscription-id', variable: 'AZURE_SUBSCRIPTION_ID')
        ]) {
          script {
            env.COMPONENTES_AFECTADOS.split(',').each { comp ->
              sh "bash infra/deploy/deploy-azure.sh ${comp} ${env.IMAGE_TAG}"
            }
          }
        }
      }
    }
  }

  post {
    success { echo "Pipeline OK — tag ${env.IMAGE_TAG}" }
    failure { echo 'Pipeline falló: revisar etapa en rojo' }
  }
}
