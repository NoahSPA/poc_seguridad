# Inventario técnico de UNIJUD

Línea base inspeccionada el 10 de diciembre de 2026. Versiones obtenidas de manifiestos, bloqueo npm, herramientas locales y artefactos Maven resueltos. La hoja de ruta incluye SBOM integral y evaluación de dependencias.

| Tecnología | Versión observada | Alcance y operación |
| --- | --- | --- |
| Angular core, common, forms, platform-browser y compiler | 22.3.0 | UI standalone. `npm ci` usa un bloqueo v3 con 392 entradas, incluidas variantes opcionales. |
| Angular CLI, build y compiler-cli | 22.3.0 | Compilación local. Maven incorpora HTML, JS y CSS al JAR. |
| TypeScript y RxJS | 6.0.3 y 7.8.2 | Compilación estricta y llamadas HTTP de Angular. |
| Node.js y npm | 24.24.0 y 11.21.3 | Solo build. ZIP fijado y verificado por bootstrap. [Compatibilidad de Angular](https://angular.dev/reference/versions) |
| Spring Boot | 4.0.10 | BOM y starters MVC, Security, JDBC, Flyway y test. [Requisitos de Spring Boot 4.0](https://docs.spring.io/spring-boot/4.0/system-requirements.html) |
| OpenAPI de la PoC | 3.0.3 generado en prueba | No se añadió `springdoc`. El documento sale de `RequestMappingHandlerMapping` y no abre una ruta pública. [ADR-016](../architecture/ADR-016-contrato-api.md) |
| Spring MVC, Spring Security y Tomcat embebido | 7.0.11, 7.0.9 y 11.0.27 | API, protección HTTP y servidor TLS local. |
| Flyway, HikariCP y Oracle JDBC | 13.13.0, 7.0.2 y ojdbc11 | El backend usa exclusivamente Oracle 19c aislado. Flyway aplica `db/migration-oracle`; H2 y sus migraciones fueron retirados. [ADR-009](../architecture/ADR-009-oracle-runtime.md) |
| Jackson Databind y JUnit Jupiter | 3.1.8 y 6.0.3 | JSON para DTOs y pruebas de integración en puerto aleatorio. |
| ArchUnit JUnit 6 | 1.5.1 | Solo pruebas. Comprueba separación y dependencias de los módulos. No entra en el JAR. |
| Temurin y Maven | 25.0.5.1+2 y 3.10.3 | Bootstrap local en `.tools`, sin cambiar herramientas del equipo. Spring Boot sigue en 4.0.10. |
| PowerShell y Chrome | 7.6.9 y 157.0.8103.79 | Script de inicio y navegador de la verificación previa. Windows x64. |
| Docker Engine y Compose | 29.7.2 y v5.5.0 | Motor Linux amd64 en Docker Desktop. El Compose actual configura el perfil `oracle` y un puerto HTTPS de loopback. El arranque anterior con volumen H2 conserva su propia evidencia. [Operación](../../docker/README.md) · [Evidencia histórica](../../evidence/docker/ARRANQUE.md) |
| Oracle Database 19c | `container-registry.oracle.com/database/enterprise:19.3.0.0` | Imagen seleccionada mediante `ORACLE_19C_IMAGE`. SID `UNIJUD`, servicio `unijudpdb`. UC-01 pasó E2E por HTTPS con el PDB nuevo `UNIJUDG1`. Queda pendiente repetir la creación de una CDB desde cero en el Compose principal. [Operación](../../docker/README.md) · [G1 Oracle](../../evidence/g1/ORACLE.md) |
| Imágenes base de Docker | Node 24.24.0 y Temurin 25.0.5.1+2 | Bases fijadas por digest en el Dockerfile. La imagen no se reconstruyó al cambiar el JDK, así que el gate G5 anterior no cubre esta base. La etapa Maven instala 3.10.3 con SHA-512 fijado. [Dockerfile](../../docker/image/Dockerfile) |

La PoC sirve UI y API en `127.0.0.1:8443` con certificados locales de ejecución. Los procesos de verificación usan puertos efímeros de loopback. El bootstrap obtiene herramientas de Node.js, Eclipse Adoptium y Maven Central. Las dependencias se resuelven desde npm y Maven Central y se conservan en cachés locales. Las versiones exactas viven en `frontend/package-lock.json`, `backend/pom.xml` y `scripts/bootstrap.ps1`.

## Dependencias efectivas del JAR de SEC-002

`jar tf backend/target/unijud-poc-0.1.0-SNAPSHOT.jar` enumeró 51 archivos JAR en `BOOT-INF/lib/`. El [resultado de SEC-002](../../evidence/uc-01/SEC-002.md) contiene la huella de ese artefacto.

| Familia y versión | Módulos o artefactos |
| --- | --- |
| Spring Boot `4.0.10` | `spring-boot` y sus módulos `autoconfigure`, `flyway`, `http-converter`, `jackson`, `jarmode-tools`, `jdbc`, `persistence`, `security`, `servlet`, `sql`, `tomcat`, `transaction`, `web-server`, `webmvc`. |
| Spring Framework `7.0.11` | `spring-aop`, `spring-beans`, `spring-context`, `spring-core`, `spring-expression`, `spring-jdbc`, `spring-tx`, `spring-web`, `spring-webmvc`. |
| Spring Security `7.0.9` | `spring-security-config`, `spring-security-core`, `spring-security-crypto`, `spring-security-web`. |
| Tomcat `11.0.27` | `tomcat-embed-core`, `tomcat-embed-el`, `tomcat-embed-websocket`. |
| Datos y serialización | `HikariCP 7.0.2`, `flyway-core 11.14.1`, Oracle JDBC, `jackson-annotations 2.21`, `jackson-core` y `jackson-databind` en `2.21.8` y `3.1.8`, `snakeyaml 2.5`. |
| Logging y observación | `commons-logging 1.3.6`, `jul-to-slf4j` y `slf4j-api 2.0.20`, `log4j-api` y `log4j-to-slf4j 2.25.5`, `logback-classic` y `logback-core 1.5.38`, `micrometer-commons` y `micrometer-observation 1.16.9`. |
| Anotaciones | `jakarta.annotation-api 3.0.0`, `jspecify 1.0.1`. |

La evaluación de G5 generó SBOM CycloneDX de frontend, backend, pruebas, Observatorio, plugins, distribución Maven y sistema operativo. Maven `3.10.3` distribuye Guava `33.8.0-jre`. Maven Site `3.22.0` sigue resolviendo Jetty `9.4.58.v20250814` y conserva dos avisos altos y dos moderados. Para el corte evaluado, las cuatro coincidencias están aisladas en la herramienta auxiliar. [Evidencia vigente de G5](../../evidence/g5/G5-ALCANCE-2026-12-11.md)

## Toolchain de operación del 14/12/2026

| Elemento | Versión o fuente | Función |
|---|---|---|
| PowerShell en Windows x64 | Mínimo 7.4. Se usó 7.7.0 | Lanzadores, estado y cierre selectivo |
| Node/npm | 24.24.0 / 11.21.3 en bootstrap | Build y ejecución de Angular; build y HTTP estático del observatorio |
| Temurin/Maven | 25.0.5.1+2 / 3.10.3 | Build del backend con Maven verificado mediante SHA-512 en Docker |
| Angular en Docker | Lockfile existente y base Node fijada por digest | Servidor de desarrollo HTTPS en un contenedor separado |
| Runtime Docker backend | Base JRE fijada y paquetes de glibc fijados más curl | curl ejecuta el probe HTTPS con el certificado de la aplicación |
| Observatorio Docker | Node fijado, lockfile del observatorio y catálogo curado | Compila una instantánea estática. Los índices externos ausentes se indican en la vista |

Las imágenes de ejecución actuales necesitan evidencia de análisis de suministro propia antes de extender conclusiones de G5 a este corte. [Configuración y dependencias](../operations/GUIA-RAPIDA.md#3-prerrequisitos-generales)

## Dependencias del corte Transit

| Elemento | Fuente y responsabilidad |
|---|---|
| Temurin 25.0.5.1+2 | JCA AES-GCM y Ed25519, cliente HTTP HTTPS y JFR local. |
| Jackson 3.1.8 y Spring Boot 4.0.10 | Contrato JSON, JDBC, wiring condicionado y límites transaccionales. |
| Oracle 19c con driver ojdbc11 | BLOB, bloqueo de fila, trigger de activación, rollback y rewrap por revisión. |
| OpenBao 2.7.3 por digest | API Transit, TLS, Raft, Shamir y Agent. El clúster operativo y el laboratorio reproducible tienen alcances separados. |
| JUnit y SQL*Plus | Verificación Java y ejecución de DDL/pruebas en la PDB aislada. |

[Evidencia](../../evidence/crypto/HARDENING-2026-12-14.md)
