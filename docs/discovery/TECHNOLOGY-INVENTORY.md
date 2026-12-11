# Inventario técnico de UNIJUD

Línea base inspeccionada el 10 de diciembre de 2026. Versiones obtenidas de manifiestos, bloqueo npm, herramientas locales y artefactos Maven resueltos. La hoja de ruta incluye SBOM integral y evaluación de dependencias.

| Tecnología | Versión observada | Alcance y operación |
| --- | --- | --- |
| Angular core, common, forms, platform-browser y compiler | 22.3.0 | UI standalone. `npm ci` usa un bloqueo v3 con 392 entradas, incluidas variantes opcionales. |
| Angular CLI, build y compiler-cli | 22.3.0 | Compilación local. Maven incorpora HTML, JS y CSS al JAR. |
| TypeScript y RxJS | 6.0.3 y 7.8.2 | Compilación estricta y llamadas HTTP de Angular. |
| Node.js y npm | 24.24.0 y 11.21.3 | Solo build. ZIP fijado y verificado por bootstrap. [Compatibilidad de Angular](https://angular.dev/reference/versions) |
| Spring Boot | 4.0.10 | BOM y starters MVC, Security, JDBC, Flyway y test. [Requisitos de Spring Boot 4.0](https://docs.spring.io/spring-boot/4.0/system-requirements.html) |
| Spring MVC, Spring Security y Tomcat embebido | 7.0.11, 7.0.9 y 11.0.27 | API, protección HTTP y servidor TLS local. |
| H2, Flyway y HikariCP | 2.4.240, 13.13.0 y 7.0.2 | H2 en memoria para el catálogo y en archivo para auditoría. Flyway aplica cinco migraciones del catálogo. La actualización mantuvo la lectura de la bitácora y eliminó la advertencia. [Evidencia](../../evidence/docker/REVISION.md) |
| Jackson Databind y JUnit Jupiter | 3.1.8 y 6.0.3 | JSON para DTOs y pruebas de integración en puerto aleatorio. |
| Temurin y Maven | 21.0.13.1+2 y 3.10.3 | Bootstrap local en `.tools`, sin cambiar herramientas del equipo. |
| PowerShell y Chrome | 7.6.9 y 157.0.8103.79 | Script de inicio y navegador de la verificación previa. Windows x64. |
| Docker Engine y Compose | 29.7.2 y v5.5.0 | Motor Linux amd64 en Docker Desktop. La imagen de aplicación y el inicializador usan el mismo runtime, con un volumen H2 y un único puerto HTTPS de loopback. [Evidencia](../../evidence/docker/ARRANQUE.md) |
| Oracle Database 19c | `container-registry.oracle.com/database/enterprise:19.3.0.0` | Compose aparte. La aplicación sigue en H2. SID `UNIJUD`, servicio `unijudpdb`, listener en `127.0.0.1:1521`. Contenedor `poc-oracle19c` observado `healthy` el 10/12/2026 a las 20:11 UTC. [Operación](../../docker/README.md) |
| Imágenes base de Docker | Node 24.24.0 y Temurin 21.0.13.1+2 | Bases fijadas por digest. La etapa Maven instala 3.10.3 con SHA-512 fijado. [Dockerfile](../../docker/image/Dockerfile) |

La PoC sirve UI y API en `127.0.0.1:8443` con certificados locales de ejecución. Los procesos de verificación usan puertos efímeros de loopback. El bootstrap obtiene herramientas de Node.js, Eclipse Adoptium y Maven Central. Las dependencias se resuelven desde npm y Maven Central y se conservan en cachés locales. Las versiones exactas viven en `frontend/package-lock.json`, `backend/pom.xml` y `scripts/bootstrap.ps1`.

## Dependencias efectivas del JAR de SEC-002

`jar tf backend/target/unijud-poc-0.1.0-SNAPSHOT.jar` enumeró 51 archivos JAR en `BOOT-INF/lib/`. El [resultado de SEC-002](../../evidence/uc-01/SEC-002.md) contiene la huella de ese artefacto.

| Familia y versión | Módulos o artefactos |
| --- | --- |
| Spring Boot `4.0.10` | `spring-boot` y sus módulos `autoconfigure`, `flyway`, `http-converter`, `jackson`, `jarmode-tools`, `jdbc`, `persistence`, `security`, `servlet`, `sql`, `tomcat`, `transaction`, `web-server`, `webmvc`. |
| Spring Framework `7.0.11` | `spring-aop`, `spring-beans`, `spring-context`, `spring-core`, `spring-expression`, `spring-jdbc`, `spring-tx`, `spring-web`, `spring-webmvc`. |
| Spring Security `7.0.9` | `spring-security-config`, `spring-security-core`, `spring-security-crypto`, `spring-security-web`. |
| Tomcat `11.0.27` | `tomcat-embed-core`, `tomcat-embed-el`, `tomcat-embed-websocket`. |
| Datos y serialización | `HikariCP 7.0.2`, `flyway-core 11.14.1`, `h2 2.4.240`, `jackson-annotations 2.21`, `jackson-core` y `jackson-databind` en `2.21.8` y `3.1.8`, `snakeyaml 2.5`. |
| Logging y observación | `commons-logging 1.3.6`, `jul-to-slf4j` y `slf4j-api 2.0.20`, `log4j-api` y `log4j-to-slf4j 2.25.5`, `logback-classic` y `logback-core 1.5.38`, `micrometer-commons` y `micrometer-observation 1.16.9`. |
| Anotaciones | `jakarta.annotation-api 3.0.0`, `jspecify 1.0.1`. |

Para el gate de suministro, exportar el árbol de Maven y un SBOM CycloneDX de frontend y backend. Registrar dependencias de producción y de build, versión de bases de hallazgos, criterio de actualización, propietario y evidencia de cada decisión. Selección propuesta: un escáner SCA, uno de secretos y uno SAST ejecutados localmente con configuración revisada. Estado **PENDIENTE**.
