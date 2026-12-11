# Registro de progreso de UNIJUD

| Fecha UTC | Estado | Trabajo y evidencia | Dependencia y siguiente acción |
| --- | --- | --- | --- |
| 2026-12-10 14:39 | **VERIFICADO** | Inspección documental inicial y huellas de fuentes. [Diagnóstico](discovery/PROJECT-ASSESSMENT.md) | Base para estructura inicial. |
| 2026-12-10 14:58 | **VERIFICADO** | Arranque público sintético previo al corte. JAR `99b265fcaf05ed7ad2afc47faebf7f76fe30bacff7e38c695b0add77531b0c10`. [Evidencia histórica](../evidence/uc-01/ARRANQUE-LOCAL.md) | SEC-002 pendiente en esa revisión. |
| 2026-12-10 15:02 | **VERIFICADO** | Reinspección de árbol, configuración, dependencias y diez skills. Dio origen al diagnóstico, modelo STRIDE, decisiones, backlog, matriz y gates que se publicaron antes de editar código. | Iniciar corte de identidad y probar SEC-002 con componentes reales. |
| 2026-12-10 15:14 | **VERIFICADO** | SEC-002 respondió `200` con la sesión válida. `401` anónimo y tras logout. Nueve pruebas aprobadas, más el flujo en Chrome por HTTPS. Revisión independiente de código con correcciones de CSRF y orden de la estrategia de sesión. JAR `8919de306f63a5a5506c69256a185ba0c41b5f07c85b502bc0e653e203afe346`. [Evidencia](../evidence/uc-01/SEC-002.md) | B02 sigue abierto por catálogo e inactividad. B03 requiere resolver DA-04/05 y diseñar autorización por objeto, tribunal y grant. |
| 2026-12-10 15:25 | **VERIFICADO** | UC-02 por rol y tribunal. SEC-003 `403`, SEC-004 `200` y SEC-005 `403`. Quince pruebas aprobadas y comprobación en Chrome por HTTPS. Revisión de precedencia de clasificación corregida y cubierta. JAR `1e98341427a667d2eb1440640dac14edea99856c86941c76521e0d61d30af5ad`. [Evidencia](../evidence/uc-02/SEC-003-004.md) | B03 sigue abierto por grants y concurrencia. B04/B05 condicionan la entrega de contenido. |
| 2026-12-10 16:19 | **VERIFICADO** | B04: SEC-017/018/019 y rotación de la PoC. Veinticuatro pruebas aprobadas, revisión independiente y descifrado autorizado comprobado con `204` vacío en Chrome por HTTPS. JAR `f4fca07b7cd58e6e7fdc2ad4ac9b943c9f9e5c70d75a675e3a7acb48b86852fe`. [Evidencia](../evidence/uc-03/SEC-017-019.md) | B05 y SEC-024 condicionan la entrega del documento. |
| 2026-12-10 16:39 | **VERIFICADO** | B05 para entregas y UC-07: SEC-022/023/024, privilegios de auditoría y reapertura del evento tras reiniciar la PoC. Treinta pruebas aprobadas y revisión independiente. JAR `34dc7ce50d66d3df8e1953202800f2fe49ae4e26cef920bdf397d2a9a9dd3c1b`. [Evidencia](../evidence/uc-07/SEC-022-024.md) | B03 conserva grants y su evento atómico. DA-08 conserva retención y dispositivo operativos. |

Para continuar, parte del [plan maestro](IMPLEMENTATION-PLAN.md), consulta los estados de la [matriz](security/ASVS-MATRIX.md) y registra el próximo cambio con comando, hash, resultados, bloqueos y siguiente acción. La aceptación final corresponde al equipo humano.

## 2026-12-10 17:08 UTC

B03, UC-05 y UC-06 verificados en la PoC. SEC-008/009/010, concurrencia y rollback de auditoría aprobados. JAR 271e122b448295e7a92a96503fc16effe1b39ee3268d57e5f07d16a9d3440066. [Evidencia](../evidence/uc-06/SEC-008-010.md). Quedan pendientes el reinicio completo con grants y la revocación administrativa de sesiones.

## 2026-12-10 17:13 UTC

UC-04 verificado con SEC-020 y SEC-021. 38 pruebas aprobadas y revisión independiente. [Evidencia](../evidence/uc-04/SEC-020-021.md). Pendiente prueba de posesión de B06.

## 2026-12-10 17:16 UTC

**VERIFICADO** el arranque con Docker Compose y el build Linux amd64. Pasaron 38 pruebas. Por HTTPS se verificaron los flujos sintéticos y la conservación de auditoría y delegaciones tras reiniciar `app`. El runtime de solo lectura requirió secretos por archivo, montados por servicio. Pendiente revisión independiente de este corte. [Comandos, huellas y resultados](../evidence/docker/ARRANQUE.md)

## 2026-12-10 17:19 UTC

**B06 VERIFICADO EN POC**. SEC-025 y SEC-027 aprobados en un build de 40 pruebas. La revisión independiente identificó la ruta de verificación del sobre y se incluyó en el límite con su prueba de saturación. JAR `04f9be268929b138e8ea3a2a8f28a12447411f43c0627bf53eb3dcfd70c2d938`. Quedan pendientes SEC-035 y las decisiones de identidad y límites para el entorno compartido. [Evidencia](../evidence/b06/SEC-025-027.md)

## 2026-12-10 17:45 UTC

**B08 · Medición y SEC-035 verificados**. Ejecutadas 640 operaciones HTTPS en dos corridas con 1 y 10 sesiones sintéticas. La suite reproducible aprobó 42 pruebas, incluidas las dos fallas aisladas de permisos y su recuperación. G7 sigue abierto por latencia de autorización y auditoría y falta de medición con adjunto de 1 MB. La revisión independiente condujo a aislar la configuración del benchmark y separar sus resultados por corrida. [Informe](../evidence/b08/PERFORMANCE-REPORT.md) · [SEC-035 y huella del JAR](../evidence/b08/SEC-035.md)

## 2026-12-10 19:00 UTC

**G7 VERIFICADO EN POC**. La línea base de 1 MiB reprodujo los picos y las dos corridas con pool del escritor cumplieron los objetivos con 1 y 10 sesiones. Se correlacionaron 320 entregas sobre 640 operaciones posteriores al cambio. La suite aprobó 43 pruebas y se revisaron de forma independiente la atomicidad y la siembra del fixture. JAR `b2e88b85ee9110d51218b3c5fc16cd4a354015d09c5b677bb7956ecd8840c374`. Ampliación a 25 y 50 sesiones pendiente como ensayo de capacidad. [Datos y reproducción](../evidence/g7/PERFORMANCE-REPORT.md)

## 2026-12-10 22:17 UTC

**G6 VERIFICADO EN POC**. Pasaron 45 pruebas, incluidas la falla simulada del proveedor local durante el login y la indisponibilidad controlada del almacén documental H2. Se verificaron bloqueo, recuperación y auditoría de las entregas ordinaria y excepcional. La documentación conserva el alcance de las sesiones ya autenticadas y la evidencia previa de reinicio, KEK, auditoría y permisos. [Evidencia, reproducción y huellas](../evidence/g6/RESILIENCIA.md)

## 2026-12-10 22:26 UTC

**G5 VERIFICADO EN LA COPIA LOCAL**. Cuatro SBOM CycloneDX, OSV sin avisos sobre 498 coordenadas, Gitleaks con control positivo y cero coincidencias en el árbol y el JAR, y dos advertencias SAST revisadas como falsos positivos. Quedan pendientes historial Git, paquetes base de imagen y CI. [Comandos, resultados y alcance](../evidence/g5/G5-SUMINISTRO.md)

## 2026-12-10 22:39 UTC

**G5 BLOQUEADO PARA ACEPTACIÓN**. Trivy inventarió Ubuntu 24.04 de la imagen final y registró tres incidencias altas del mismo CVE en glibc. OSV verificó 691 coordenadas con 40 avisos de plugins y el evaluador local rechazó el corte. El workflow de GitHub Actions quedó implementado y validado estáticamente. Se probó Gitleaks histórico con un repositorio descartable; no se encontró clon Git del proyecto. Quedan pendientes remediación, historial real y ejecución en CI remota. [Evidencia ampliada](../evidence/g5/G5-AMPLIACION.md)

## 2026-12-10 23:03 UTC

**G5 · Remediación del alcance solicitado verificada**. Glibc parcheada y cero avisos altos o críticos en Trivy. OSV no encontró avisos en las dependencias de los plugins activos. La imagen y Maven local aprobaron 45 pruebas cada uno y Gitleaks no detectó coincidencias. El gate integral permanece bloqueado por plugins fuera de `clean verify` e historial; también queda pendiente Plexus en la distribución Maven. [Evidencia y reproducción](../evidence/g5/G5-REMEDIACION.md)

## 2026-12-10 23:15 UTC

**G5 · Maven 3.9.16 y Plexus Utils 3.6.1 verificados**. Los 52 JAR de Windows y del constructor Linux coinciden por SHA-256. Se corrigieron `install`, `deploy`, BeanUtils y jsoup en Site. El nuevo build y los escaneos dejaron dos avisos altos de Jetty en Site y uno de Guava en Maven. Quedan además historial Git real y ejecución remota de CI. [Evidencia ampliada](../evidence/g5/G5-TOOLCHAIN.md)

## 2026-12-10 19:01 UTC

**VERIFICADA** la revisión independiente de Docker y la actualización a Flyway 13.13.0 con H2 2.4.240. El arranque en `desktop-linux` requiere acceso válido a la bitácora y termina con error si falta el archivo de una bitácora inicializada. Se aplicaron cinco migraciones sin la advertencia y se recuperaron eventos del volumen existente y tras reiniciar. Maven aprobó 43 casos y omitió el benchmark condicionado. [Hallazgos, comandos y huellas](../evidence/docker/REVISION.md)

## 2026-12-10 19:20 UTC

**IMPLEMENTADO** el Compose aislado de Oracle 19c en `docker/compose/oracle.yaml`. La aplicación sigue en H2. El listener queda en `127.0.0.1:1521`, la clave sintética en `.poc/docker-secrets/ORACLE_PASSWORD` y el volumen fuera del proyecto `unijud-poc`. [Operación](../docker/README.md)

## 2026-12-10 23:32 UTC

**IMPLEMENTADA** la migración de runtime a Oracle 19c: perfil Spring `oracle`, Flyway en `db/migration-oracle`, bitácora en `AUDIT_OWNER` vía `POC_AUDIT_JDBC_URL`, Compose unificado con servicio `oracle` y secretos `ORACLE_JUDICIAL_PASSWORD` / `POC_KEK_V1`. Las pruebas Maven siguen en perfil `h2` (46 casos, 0 fallos). Pendiente: verificación E2E en Docker con imagen Oracle autorizada. [ADR-009](architecture/ADR-009-oracle-runtime.md)

## 2026-12-10 20:11 UTC

**VERIFICADO** el arranque de `poc-oracle19c` con `container-registry.oracle.com/database/enterprise:19.3.0.0` (`sha256:2df7530ac81566f8659e13d41fda029e5c08a983147e5b372b173476a74ab62e`). La creación terminó con `DATABASE IS READY TO USE` y el contenedor quedó `healthy`. El listener tiene la instancia `UNIJUD` en `READY` y el servicio `unijudpdb`. La aplicación no usa esta base.

## 2026-12-10 16:55 UTC-3

**IMPLEMENTADO** el primer portal del observatorio en `observatory/`. Es estático, no arranca la PoC y calcula gates y madurez desde el catálogo. `node --test observatory/tests/rules.test.mjs` aprobó la prueba del motor. El veredicto calculado queda **NO APTO**: G3 fallido, G5 y otros gates sin evidencia, G7 aprobado solo para el alcance publicado de 1 y 10 sesiones. No hay commit: el directorio no es un repositorio Git. [Arquitectura](architecture/OBSERVATORY-ARCHITECTURE.md) · [Plan](OBSERVATORY-IMPLEMENTATION-PLAN.md)

## 2026-12-10 17:26 UTC-3

**IMPLEMENTADO** Tailwind CSS 4.3.5, Lucide 1.89.0 y Apache ECharts 6.1.0 en el observatorio. El build compila el CSS y copia los scripts a `dist/vendor`. El navegador no usa CDN. Los gráficos usan solo recuentos y p95 declarados o extraídos. La prueba del motor se volvió a aprobar antes de este ajuste visual. Veredicto sigue **NO APTO**. No se reejecutó la PoC.

## 2026-12-10 21:58 UTC-3

**EJECUTADA** la suite Maven de la PoC e **IMPORTADO** su XML en el observatorio. Comando: `mvn -B -ntp -f backend/pom.xml clean test`, perfil `h2`, Temurin 21.0.13.1+2, Maven 3.10.3, Windows. Inicio 21:56:46 UTC-3, fin 21:58:14 UTC-3, salida 0. Surefire: 46 casos, 45 aprobados, 0 fallos, 0 errores, 1 omitido. El omitido es `AuditIntegrationTest#measuresPublicAndDelegatedContentOverHttps` porque no existe `UNIJUD_B08_RESULTS`. Diecinueve SEC quedan atados por el prefijo del método. SEC-014, SEC-028, SEC-031, SEC-032, SEC-033 y SEC-034 siguen verificados solo por documento. JaCoCo y CycloneDX no se generaron. El veredicto del portal no se recalifica por este conteo. [Plan del observatorio](OBSERVATORY-IMPLEMENTATION-PLAN.md)

## 2026-12-10 22:06 UTC-3

**ACTUALIZADO** el reloj del observatorio a UTC-3 fijo. Los instantes del catálogo, del historial y de la corrida Surefire quedaron en `-03:00`. El mismo instante se conserva: 00:58:14 UTC pasa a 21:58:14 UTC-3 del 10 de diciembre. Las regeneraciones nuevas usan ese desplazamiento. El veredicto sigue **NO APTO**.

## 2026-12-10 22:14 UTC-3

**IMPLEMENTADO** el acceso desde la pantalla Angular a los flujos de la API: consulta pública, acceso reservado, verificación del sobre, descarga con firma Ed25519, delegación, revocación, simulación, grant excepcional y pesquisa. La clave privada permanece en memoria y se descarta al cerrar sesión. El build `npm run build` con Node 24.24.0 terminó en `frontend/dist/unijud`. En `http://127.0.0.1:4181` se recorrieron esas acciones contra un respondedor local de un solo uso, no contra la PoC de `https://127.0.0.1:8443`. Ese recorrido no verifica los controles del servidor. La UI entra al JAR en el próximo empaquetado.

## 2026-12-10 22:43 UTC-3

**VERIFICADO EN POC** el cierre de los casos que faltaban para G3 y para la matriz SEC de G4. `mvn -B -ntp -f backend/pom.xml test` terminó con salida 0: 55 casos, 54 aprobados, 0 fallos, 0 errores y 1 omitido. La primera pasada falló `sec009` porque el salto de 30 minutos vencía la inactividad; se renovó la actividad dentro de los 15 minutos y la segunda pasada aprobó. UC-01 a UC-07 quedan declarados verificados para los criterios de la PoC. G3 queda **APROBADO**. G4 sigue **NO EVALUADO**: los requisitos ASVS exactos no se evaluaron y no hay reporte de escaneo importado. No hay revisión independiente. [Evidencia](../evidence/g4/SEC-006-030.md)

## 2026-12-11 12:41 UTC

Se verificó el historial del commit inicial publicado con cero hallazgos de Gitleaks. El primer workflow G5 falló en el build Docker por la ausencia de una plantilla que usa SEC-026. El Observatorio incorpora los SBOM, los escaneos locales, el historial y el resultado remoto. El gate integral G5 sigue fallido por el resultado de CI y los avisos altos del toolchain. [Publicación y verificación](../evidence/g5/G5-PUBLICACION.md)

## 2026-12-11 13:15 UTC

**SEC-026 VERIFICADO EN DOCKER**. El build local y el remoto aprobaron 54 pruebas y omitieron el benchmark condicionado. G5 completó los inventarios y los escaneos. El evaluador rechazó dos avisos altos de Jetty en Maven Site y una advertencia Semgrep en aprovisionamiento Oracle. Se actualizaron la evidencia y el Observatorio. [Ejecución y resultados](../evidence/g5/G5-SEC026.md)
