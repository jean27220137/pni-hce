# Guion para grabar la defensa de PNI-HCE

Duración sugerida de 9 a 10 minutos. Si el curso fija otra duración, conserva el orden y acorta la narración. El recorrido va del problema a una consulta clínica, un cambio de consentimiento y su evidencia de auditoría. Usa solo los datos sintéticos del piloto.

## Antes de grabar

- Abre el portal local y prepara cuatro perfiles de navegador independientes. Uno como médico, otro como administrador de la posta, otro como auditor y otro como paciente. Deja las sesiones iniciadas antes de grabar.
- Ten abiertos los diagramas de contenedores y de secuencia, la vista de cobertura, el resultado de k6 y el reporte Playwright. Usa ventanas sin notificaciones, terminales sin secretos y nombres de pestaña reconocibles.
- Si repites el ensayo, ejecuta `bash scripts/demo-reset.sh` desde la raíz. En un proyecto Compose de ensayo cuyo nombre empieza por `pni-hce-demo-`, define `PNIHCE_DEMO_COMPOSE_PROJECT` con su nombre. El reinicio de auditoría es optativo y se reserva para la base desechable.
- Para que se vean las dos consultas en Mis accesos, visita la historia con los dos médicos de la demo. Para grabar el alta, verifica antes que el buscador de `60000002` no devuelve vínculos.
- Deja preparada una captura de la degradación de una sede como respaldo. Usa la nota de rescate del [guion funcional](guion.md) si no tienes los adaptadores iniciados como contenedores. Si se traban las transiciones, graba cada segmento por separado.

## Qué mostrar y qué decir

| Tiempo | En pantalla | Narración sugerida |
|---|---|---|
| 0:00–0:45 | Portada y contexto del Nodo Sur | «Una persona puede tener antecedentes en una posta y en una clínica. El médico necesita localizarlos y ver los permitidos durante la consulta. PNI-HCE prueba esa interoperabilidad con dos establecimientos simulados en Ayacucho». |
| 0:45–2:00 | Diagramas C4 y secuencia de historia | «Cada sede conserva su historia. El portal usa Keycloak para autenticarse. El Gateway verifica el rol y consulta Consent. Después el MPI indica dónde hay registros. El Gateway solicita los resúmenes FHIR en paralelo, verifica su firma y registra el acceso». Señala los cuatro servicios, Redis y la base propia de cada servicio de datos. |
| 2:00–3:10 | Médico, búsqueda de `71234567` e historia clínica | «El índice devuelve las dos sedes. En la historia podemos distinguir de dónde viene cada antecedente. Aquí se ven las secciones FHIR y las dos firmas verificadas con la CA de prueba». Abre el tooltip de firma y muestra el Bundle solo si necesitas explicar el intercambio. |
| 3:10–4:30 | Administrador de la posta y médico | Busca la historia de `70111222` y muestra «Consentimiento requerido». Con el administrador, otorga permiso y vuelve a abrirla con el médico. Luego revoca el permiso de `45678901`, confirma y muestra el nuevo HTTP 403. «La revocación invalida la entrada de consentimiento y bloquea la consulta siguiente». |
| 4:30–5:30 | Historia con una sede indisponible y alta del DNI de ensayo | Muestra una historia con la Clínica indisponible y la Posta operativa. Restablece la clínica antes de continuar. Para el alta, ejecuta el POST autenticado del guion funcional y busca `60000002`. «El adaptador registró el vínculo en MPI y el portal devolvió el mismo identificador local». |
| 5:30–6:40 | Vistas Auditoría y Mis accesos | «El auditor puede comprobar quién consultó y exportar el resultado. La identidad se obtiene del token y se guarda el DNI enmascarado. El paciente ve los eventos asociados a su propia identidad». Muestra primero el evento recién generado y luego el recorrido del paciente. |
| 6:40–7:55 | SPEC, trazabilidad, Playwright y cobertura | «Un requisito se puede seguir desde su SPEC hasta el código y la prueba. Este ejemplo recorre la revocación. Playwright la verifica desde el navegador, y las pruebas Java validan los contratos del Gateway y los servicios». Muestra el número de pruebas y la cobertura medida de la revisión que grabas. |
| 7:55–9:10 | PostgreSQL, k6 y configuración de CI/CD | «MPI poda particiones por DNI y Audit lo hace por fecha. Redis evita repetir lecturas. Aquí se ve la corrida autenticada por Gateway. Esta medición es local, con el volumen que muestra el resultado». Señala el flujo GitHub Actions, Jenkins, Sonar y Azure. Si no hay ejecución publicada del mismo commit, identifica el escalado y el borde como configuración prevista. |
| 9:10–9:45 | Diapositiva final o informe | «El piloto valida una consulta federada, autorizada y auditable. Las siguientes verificaciones son la capacidad a escala objetivo, la observación de réplicas y los controles de borde del despliegue». Cierra con el commit, el PDF y el reporte de pruebas. |

## Respuestas que conviene ensayar

- **Por qué federar.** Cada establecimiento conserva la historia, y el índice permite ubicarla. La consulta depende de la disponibilidad de cada fuente y el portal indica los resultados parciales.
- **Qué pasa si Consent cae.** El Gateway devuelve HTTP 503 cuando no puede verificar el permiso. Un permiso ausente o revocado devuelve HTTP 403. Una sola sede indisponible se maneja de forma parcial.
- **Qué valida la firma.** En la demo se verifica el JWS con una CA de desarrollo. La acreditación y la validez legal de las firmas pertenecen a otro ámbito de evaluación.
- **Qué prueba k6.** Indica rutas, usuarios virtuales, duración, p95 y errores de esa corrida. Distingue la medición local calentada del ensayo que exige carga objetivo y del autoescalado en Azure.
- **Dónde vive la evidencia.** Indica el commit, la fecha, el ambiente y el archivo del resultado para que el jurado pueda reproducirlo.

Los criterios 1–4 se cubren en problema, diseño y trazabilidad. Los criterios 5–7 aparecen en pruebas y en el recorrido visible. Las decisiones y evidencias de escalabilidad, base de datos, DNS/CDN, caché, CI/CD y k6 cubren 8–13. La referencia del código, el informe entregable y esta exposición corresponden a 14–16.
