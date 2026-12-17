# Diagnóstico inicial de la PoC UNIJUD

## Contraste de API · 17 de diciembre de 2026

`git status --short` en `39addf5` mostró cambios locales previos en backend, compose, progreso, ADR-009, catálogo negativo, observatorio y evidencias de autorización. Esos archivos no se revirtieron. No había OpenAPI generado ni comparador. Los controladores viven bajo `backend/src/main/java` y la seguridad de borde está en `SecurityConfiguration`, con `denyAll` final. El inventario Markdown y `observatory/data/endpoints.json` son fuentes descriptivas; el JSON aprobado nuevo es la fuente del verificador. Las pruebas de autorización existentes siguen dependiendo de Oracle aislado y no se reejecutaron en este corte. Estado del contraste: **EN PROGRESO** hasta leer `evidence/api-security/run.json`.

## Reevaluación de Transit · 14 de diciembre de 2026

La demo está prevista para el viernes 18 de diciembre de 2026. El diagnóstico del estado actual está **VERIFICADO**. Las secciones de inspección inicial conservan la línea base histórica del 10 de diciembre.

## Reevaluación de Transit · 14 de diciembre de 2026

La base Git `43c74b8dfd9f0c81fc44c44616fecc92356517bc` tenía cambios locales, incluido el movimiento a `shareds/cryptography/transit`. El vertical se apoya en Spring Boot 4, Java 25, Oracle 19c y OpenBao 2.7.3. La consulta TLS confirmó instancia inicializada y desellada, Raft y Shamir 3 de 5. El respaldo Oracle, la restauración conjunta y la activación quedan pendientes. Se prioriza UC-03 con las dependencias de autorización y auditoría de UC-02 y UC-07, y se mantienen los criterios existentes de UC-01 y UC-04–06. [Auditoría](../security/crypto/AUDITORIA-JAVA-OPENBAO.md) · [Evidencia](../../evidence/crypto/HARDENING-2026-12-14.md)

## Reevaluación de G1 · 11 de diciembre de 2026

El bootstrap verifica las herramientas, Angular instala desde el lockfile y Maven empaqueta el frontend. El corte Oracle mantiene H2 para la suite. Dos instalaciones limpias produjeron el mismo JAR y UC-01 pasó por HTTPS contra un PDB Oracle 19c nuevo. La creación completa de una CDB nueva en Docker sigue pendiente de repetición. [Evidencia G1](../../evidence/g1/ORACLE.md) · [Inventario vigente](TECHNOLOGY-INVENTORY.md) · [ADR-009](../architecture/ADR-009-oracle-runtime.md)

## Reinspección previa al corte de identidad

El 10 de diciembre de 2026 a las 15:02 UTC se encontraron el backend Spring Boot, el frontend Angular, scripts de arranque y el JAR local de la primera demostración. `git status --short` confirmó que el directorio aún carece de metadatos Git. El paquete de skills dejó `AGENTS.md` y `SECURITY.md` en la raíz y restauró el texto inicial del plan maestro. El plan actualizado conserva esos requisitos y propuestas, con un enlace a la [evidencia histórica del arranque](../../evidence/uc-01/ARRANQUE-LOCAL.md).

El JAR observado tiene SHA-256 `99b265fcaf05ed7ad2afc47faebf7f76fe30bacff7e38c695b0add77531b0c10`. El bloqueo de frontend tiene SHA-256 `2a7e22b89176431376fb1582fb8f0b5d66292173a8733afcdae964ea35412aa0`. La evidencia anterior confirma el build y dos fixtures públicos en H2. La configuración de partida permitía consultar RIT anónimamente y usaba `STATELESS`. Ese resultado histórico queda fuera de SEC-002, que exige autenticación real.

| Prioridad | Brecha observada | Impacto y evidencia de salida |
| --- | --- | --- |
| P0 | Control de sesión ausente en la línea base | UC-01 carece de evidencia SEC-002. Implementar sesión opaca y ejercer login, `200` autenticado y `401` anónimo. |
| P0 | PDP, permisos dinámicos y grants pendientes | UC-02/04/05/06 dependen de identidad, resolución de recurso y decisiones vigentes en servidor. Probar alcance, vigencia y revocación. |
| P0 | Cifrado y auditoría durable pendientes | UC-03 y toda entrega reservada dependen de claves externas y de persistencia crítica antes de responder. Verificar indisponibilidad y estados parciales. |
| P0 | Pesquisa y observabilidad pendientes | UC-07 requiere filtros, privilegio de auditor, correlación y evidencia de su propia consulta. IP/UA son señales, la referencia de dispositivo requiere un mecanismo propio. |
| P0 | Límites de uso, prueba de posesión, MFA y sesión administrativa pendientes en la línea base | Evaluar SEC-025/027, ASVS aplicable y reautenticación según sensibilidad. La autenticación de un factor de la PoC tiene alcance definido. |
| P1 | Cadena de suministro y operación incompletas | Hay versiones fijadas, caché local y un build probado. Faltan inventario transitivo de Maven, SBOM, escaneos, entorno de despliegue y revisión humana. |
| P1 | Compatibilidad y persistencia | La línea base advirtió sobre H2 2.4.240. Después se verificaron cinco migraciones con Flyway 13.13.0 y la reapertura de la bitácora con las credenciales de acceso limitado. [Evidencia](../../evidence/docker/REVISION.md) |
| P1 | Evidencia de rendimiento y recuperación ausente | Establecer escenario, entorno y umbrales antes de medir. Los objetivos del plan son propuestas. |

[Inventario vigente](TECHNOLOGY-INVENTORY.md) · [Modelo de amenazas](../architecture/THREAT-MODEL.md) · [Plan y backlog](../IMPLEMENTATION-PLAN.md) · [Trazabilidad](../security/ASVS-MATRIX.md) · [Progreso](../PROGRESS.md).

## Documentación revisada

| Archivo | Función |
| --- | --- |
| [BASES-CONCURSO.md](../BASES-CONCURSO.md) | Requisitos del concurso, casos UC-01 a UC-07, pilares A–I y entregables de la demo. Prevalece sobre las propuestas de implementación. |
| [SECURITY.md](../../SECURITY.md) | Restricciones para el entorno, los datos sintéticos y los controles obligatorios. |
| [IMPLEMENTATION-PLAN.md](../IMPLEMENTATION-PLAN.md) | Arquitectura, fases, matriz inicial de 35 escenarios, herramientas y objetivos de rendimiento propuestos. |
| [AGENTS.md](../../AGENTS.md) | Forma de trabajo, definición de terminado y entregables de descubrimiento. |

## Estado del espacio de trabajo

Al inicio de la revisión, la raíz contenía solo `docs/` con los cuatro archivos anteriores. No se encontraron metadatos Git, `README.md`, código, arquetipos, manifiestos, archivos de bloqueo, scripts de build ni configuración de Compose. `git rev-parse --is-inside-work-tree` confirmó que el directorio no pertenece a un repositorio Git.

| Hallazgo | Impacto | Siguiente comprobación o alternativa |
| --- | --- | --- |
| **VERIFICADO**. Node.js `24.11.0` y npm `11.6.1` disponibles. | La versión local de Node está por debajo del mínimo `24.15.0` que Angular 22 requiere para la rama 24. | Fijar una versión compatible de Node 24 para el build local o en una imagen reproducible. [Compatibilidad oficial de Angular](https://angular.dev/reference/versions) |
| **VERIFICADO**. `java`, `javac`, `mvn` y `gradle` no se resolvieron en el `PATH` de la sesión. | El build de Spring Boot requiere preparar el entorno. La rama 4.0 requiere Java 17 o superior y admite Maven desde 3.6.3. | Validar el arquetipo institucional, si existe. Como propuesta inicial, usar JDK 21 y Maven Wrapper con versiones fijadas. [Requisitos de Spring Boot 4.0](https://docs.spring.io/spring-boot/4.0/system-requirements.html) |
| **VERIFICADO**. Clientes Docker `29.7.2` y Compose `v5.5.0` disponibles. **BLOQUEADO**. El motor Linux local no respondió en el contexto `desktop-linux`. | El arranque con Compose y el build en contenedores quedan pendientes. | Validar el motor local al preparar el entorno. JDK y Node compatibles en el host permiten iniciar el build si el motor sigue indisponible. |
| **VERIFICADO**. PowerShell `7.6.9` disponible. Git ejecutable, sin repositorio en el directorio. | Los scripts pueden diseñarse para PowerShell. La evidencia aún carece de hash de commit. | Confirmar el repositorio base o la ruta para uno nuevo. Usar hashes de los archivos inspeccionados para identificar la revisión inicial. |

Seguimiento del 10/12/2026. El motor `desktop-linux` respondió desde Docker Desktop y se verificó el arranque local con Compose, incluidas auditoría y delegaciones tras reiniciar la aplicación. [Evidencia](../../evidence/docker/ARRANQUE.md)

## Inventario inicial de dependencias

Dependencias declaradas o resueltas en este espacio de trabajo al momento de la revisión: **ninguna**. Las siguientes entradas corresponden a requisitos de las bases o a propuestas del plan. El arquetipo, las versiones exactas y las dependencias transitivas se podrán inventariar con manifiestos, archivos de bloqueo y SBOM cuando exista un build.

| Grupo | Dependencias por confirmar | Uso previsto |
| --- | --- | --- |
| Frontend | Angular 22+, Angular CLI, Node.js, npm, TypeScript y RxJS compatibles | Interfaz de consulta, permisos, simulación y pesquisa. |
| Backend | Spring Boot 4, Spring Security, JDK y Maven Wrapper como propuesta inicial | REST, validación, sesiones y autorización. JCA del JDK para criptografía. |
| Persistencia | H2 persistente aislada y Flyway como propuesta inicial. Oracle aislado si el entorno lo requiere. | Datos sintéticos, permisos, auditoría y contenido cifrado. |
| Contrato y operación | OpenAPI, Docker Compose y PowerShell. Micrometer y OpenTelemetry según necesidad. | Inventario de API, arranque reproducible y observabilidad. |
| Verificación | JUnit y Spring Security Test para integración, Playwright para los flujos de demo. Herramientas de SBOM, análisis estático, dependencias, secretos y carga por seleccionar. | Evidencia trazable y reproducible. Priorizar una herramienta por necesidad y registrar su versión y configuración. |

## Diferencias y decisiones abiertas

| Tema | Hallazgo y decisión pendiente |
| --- | --- |
| Estructura | El plan propone `AGENTS.md` y `SECURITY.md` en la raíz. Ambos están bajo `docs/`. Mantener esa ubicación durante el diagnóstico y acordar la ubicación canónica al definir el repositorio base. |
| Pilar C | Las bases incluyen nonce y firma de dispositivo en operaciones sensibles. La política plantea evaluar WebAuthn y el plan admite documentar una brecha. Definir operaciones cubiertas, criterio de aceptación y mecanismo estándar. Si queda pendiente, registrarlo como brecha. |
| UC-02 y UC-05 | Elegir entre 403 y resumen no identificable como respuesta para causa reservada. Definir qué sucede con solicitudes en curso cuando se revoca un grant. La reevaluación de solicitudes posteriores sigue siendo obligatoria. |
| UC-04 y UC-06 | Acordar TTL máximo por tipo de grant, autoridad del otorgante y comportamiento ante su pérdida de autoridad. Acotar cada grant por identidad, acción y recurso, con registro auditable. |
| UC-07 | Las bases exigen pesquisa por usuario y fecha, IP, dispositivo, acción y resultado. La matriz inicial cubre acceso y auditoría de la consulta. Agregar criterios para cada filtro y definir la referencia de dispositivo, diferenciándola de IP y User-Agent. |
| Evidencia y plazos | El calendario presupone un arranque temprano de implementación. Con solo documentación, hay que resolver primero el build y las decisiones que afectan a varios UC. La matriz de trazabilidad, los resultados de pruebas, la medición y las referencias ASVS aplicables quedan pendientes. |

## Plan adaptado hacia la demo

Propuesta para el espacio de trabajo actual. Los siete UC son obligatorios. Cada corte incorpora los controles y el registro de evidencia del flujo correspondiente.

| Orden | UC | Criterio para cerrar el corte |
| --- | --- | --- |
| 1 | UC-01, UC-02 y base de UC-05 | Arranque reproducible, sesión de servidor por HTTPS, consulta de RIT sintético y acceso a causa reservada según autorización y tribunal. Una sesión revocada pierde acceso en la siguiente solicitud. |
| 2 | UC-03 | Cifrado envelope AES-GCM, claves separadas de la BD y auditoría crítica durable antes de entregar contenido. Una cuenta de mantenimiento de BD observa solo ciphertext y el servidor entrega contenido únicamente con autorización y verificación de integridad. |
| 3 | UC-06, UC-04 y cierre de UC-05 | B delega a A lectura de una causa reservada por tiempo acotado. Soporte ve datos sintéticos por defecto y accede a un fixture protegido con grant administrativo, motivo y ticket. Cada solicitud reevalúa alcance, expiración y revocación, con la misma sesión activa. |
| 4 | UC-07 | El auditor consulta eventos por los filtros requeridos y la consulta queda auditada. Una identidad sin el rol correspondiente recibe una denegación. El corte reutiliza los eventos generados desde las etapas anteriores. |
| 5 | UC-01 a UC-07 y pilares A–I | Ejecutar la matriz aplicable en la PoC aislada, guardar evidencia, medir el flujo público y reservado, documentar brechas y ensayar la demo de 15–25 minutos con otro integrante si está disponible. |

Estructura mínima propuesta al iniciar el código: `backend/` y `frontend/` con build y versiones fijadas, `README.md` con arranque reproducible, `docs/` para decisiones y trazabilidad, y `evidence/` para los primeros resultados. Incorporar scripts, configuración de arranque y pruebas de extremo a extremo a medida que existan cortes ejecutables.

## Evidencia de la inspección

- Entorno: Windows, PowerShell `7.6.9`, `C:\Projects\CAPJ\PoC_Seguridad`. Huellas obtenidas el `2026-12-10T14:39Z` con `Get-FileHash -Algorithm SHA256`.
- Comandos: `Get-ChildItem -Force`, `rg --files --hidden`, `git rev-parse --is-inside-work-tree`, `Get-Command`, `node --version`, `npm.cmd --version`, `docker --version`, `docker compose version`, `docker context inspect` y `docker version` en el contexto local.
- Estado evaluado: archivos al inicio de la revisión, antes de actualizar el registro del plan.

| Archivo | SHA-256 inicial |
| --- | --- |
| `AGENTS.md` | `307e4bee2a5b47df03e0ebf7e15fef5bc88407394f63582cee75afb678f4cf48` |
| `BASES-CONCURSO.md` | `33af17900ca9b09a97e76fe29a04985b034e24265a0159d4a3d41828483777af` |
| `IMPLEMENTATION-PLAN.md` | `3c87bd2b7e39cff5d19c152b05b406e4f7ba76745c994d8aeccfbd5a2d3f0d07` |
| `SECURITY.md` | `9e502ccd36764e7ef437599a89334a04841d6d6d3269af2c32f393a8ea4435ed` |

El espacio de trabajo carece de aplicación ejecutable. El alcance de la verificación fue documental y de disponibilidad de herramientas.

## Seguimiento de operabilidad del 14/12/2026

El checkout contiene `backend/`, `frontend/` y `observatory/`. La distribución histórica, un solo JAR con Angular integrado, sigue disponible. Los nuevos lanzadores permiten procesos Angular y observatorio separados. Oracle y el aprovisionamiento de auditoría son dependencias del backend. La matriz RUN conserva las diferencias entre inicio de procesos, build, validación de evidencia y cobertura funcional. [Matriz RUN](../../evidence/run/VALIDACION.md)
