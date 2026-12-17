# Plan maestro vivo — UNIJUD Security Reference Architecture

El plan se inició el 10/12/2026 y la demo está prevista para el 18/12/2026.

## Línea base conceptual 1.0 — decisión del 15-12-2026

El esquema Flyway V1–V6 y la bitácora mínima quedan como legado. `UNIJUD_APP` es la base central y el modelo nace vacío ahí; si esa instancia no se puede vaciar, se crea un PDB nuevo con un `UNIJUD_APP` vacío. El destino es el paquete aprobado en [security-baseline](security-baseline/README.md): ocho roles, matriz de 39 permisos, motor de políticas y el diccionario de 43 tablas. El inventario está en [INVENTORY.md](security-baseline/inventario/INVENTORY.md), las brechas en [GAP-ANALYSIS.md](security-baseline/inventario/GAP-ANALYSIS.md) y la trazabilidad D01–D202 en [TRACEABILITY.csv](security-baseline/inventario/TRACEABILITY.csv). El corte y la realineación de roles están en [ADECUACION-PLAN.md](security-baseline/inventario/ADECUACION-PLAN.md). Esta decisión no reescribe los estados históricos de las secciones siguientes. D71 y D95 siguen propuestas pendientes.

La arquitectura objetivo, con IdP, KMS y servicios remotos, sigue en **PROPUESTA**. Los límites del monolito ya implementado quedaron revisados en G2. [ADR-011](architecture/ADR-011-limites-de-modulos.md). La [línea base inspeccionada](discovery/PROJECT-ASSESSMENT.md) incluye un arranque local probado y una consulta sintética previa a la autenticación. El [registro persistente](PROGRESS.md) identifica la revisión de cada resultado.

## 1. Arquitectura propuesta
Monolito modular Spring Boot 4.0.10 y Java 25, con cortes `features` y `shareds` tomados como referencia del arquetipo. Angular 22.3 standalone y enrutado, empaquetado en el mismo JAR. REST, Oracle 19c aislado con migraciones Flyway, Docker Compose reproducible y same-origin TLS. No Redis, RabbitMQ, Kubernetes, Native Federation ni caché de autorización. Introducir solo con necesidad demostrada. Adaptadores para futuro IdP/KMS, sin implementar integración MAO/APISIX completa. [ADR-015](architecture/ADR-015-cortes-verticales.md).

```mermaid
flowchart TD
 A[Angular: consulta, permisos, simulación, pesquisa] -->|HTTPS cookie opaca y CSRF| B[Spring Security / PEP]
 B --> C[PDP: roles, atributos, grants, restricciones]
 C -->|permitir| D[Dominio judicial]
 C -->|denegar| E[Auditoría de decisión]
 D --> F[Crypto: envelope AES-GCM]
 F --> G[(BD aislada)]
 F --> H[KeyProvider externo]
 D --> E
 E --> G
 B --> I[Logs, métricas, trazas]
```

Módulos: identity, authorization, grants, cryptography, audit, devicetrust, judicial, simulation, observability. Separar PEP de PDP y reglas de controladores. Contrato conceptual `AuthorizationService.evaluate(subject, action, resource, context) -> decision(allowed, reasonCode, policyVersion, decisionId)`. Identidad y recurso derivados del servidor. Denegación no revela información sensible.

Orden: validar sesión/identidad → resolver recurso/sensibilidad → restricciones y deny explícito → roles y atributos actuales → grants actuales aplicables → obligaciones/contexto → decisión → descifrado y auditoría crítica durable antes de entregar contenido. Registrar decisión y resultado real por separado cuando necesario.

## 2. Fixtures mínimos
Propuesta: 8 usuarios, 12 causas, 24 documentos, 2 tribunales, 2 competencias (Laboral/Civil). No es requisito cuantitativo. A funcionario receptor, B delegado autorizado, C otro tribunal, D juez, E administrador de permisos, F soporte/simulador, G auditor, H consulta general. Usar contenido sintético inequívoco. Administrador no tiene lectura reservada implícita.

Grant: grantId, grantorId, granteeId, action, resourceType, resourceId, validFrom, expiresAt, reason, ticketReference, revokedAt, revokedBy. Validación de alcance y autoridad; sin auto-otorgamiento ni subdelegación inicial; revocación confirmada aplica a nuevas solicitudes. Definir tratamiento de solicitudes en vuelo, pérdida de autoridad del otorgante y límites TTL. Reloj UTC inyectable para pruebas deterministas.

## 3. Fases y entregables
| Fase | Trabajo | Salida verificable |
|---|---|---|
| 0 Descubrimiento | Repos, Git, convenciones, dependencias, versiones, permisos, herramientas, entornos, riesgos | PROJECT-ASSESSMENT, inventario, plan adaptado; sin cambios externos |
| 1 Diseño | STRIDE, activos, fronteras, flujos, casos de abuso, ADR, ASVS | Modelo de amenazas, diagramas, matriz trazable, riesgo residual |
| 2 Sesiones | Spring Security, TLS, cookies, CSRF, fijación, expiración, revocación, hash estándar, rate limiting | Pruebas reales positivas/negativas de ciclo de sesión |
| 3 Authz | PDP/PEP, RBAC/ABAC, recurso, grants, restricciones y concurrencia | UC-01/02/05/06 y pruebas de permisos sin relogin |
| 4 Cifrado | AES-GCM envelope, DEK/KEK, nonce/AAD, versionado, rotación, fallo cerrado | UC-03, lectura BD solo ciphertext, integridad, rotación |
| 5 Auditoría | Eventos durables, append-only, consulta auditor, correlación, atomicidad | UC-07, pesquisa auditada, fallos críticos controlados |
| 6 UI/API | Angular, CSP, DTO, CSRF, headers, no-store, límites, simulación, prueba de posesión | UC-04, protección API sin depender del cliente; brecha C si corresponde |
| 7 Verificación | Unit, integración real, E2E, análisis dependencias/secretos, arquitectura, revisión | Reportes reales, trazabilidad, hallazgos clasificados |
| 8 Medición | Latencia, concurrencia moderada, CPU/memoria, fallos y recuperación | Informe reproducible, sin debilitar controles |
| 9 Entrega | Scripts, manual, informe madurez, demo, revisión independiente | Otro integrante puede operar y explicar; cierre humano |

## 4. Auditoría y criptografía
Eventos mínimos: AUTH_LOGIN_SUCCESS/FAILURE, SESSION_REVOKED, ACCESS_ALLOWED (según sensibilidad), ACCESS_DENIED, RESERVED_CONTENT_ACCESS, GRANT_CREATED/REVOKED, GRANT_EXPIRED (según mecanismo), SIMULATION_ACCESS, EXCEPTIONAL_ACCESS_GRANTED, AUDIT_QUERY_EXECUTED, CRYPTO_INTEGRITY_FAILURE, KEY_ROTATED. Referencia sesión no reutilizable, identidad, recurso, acción, resultado, decisión, política, request ID, IP/UA, referencia dispositivo, UTC. No registrar contenido reservado, tokens ni secretos. No presentar IP/UA como identidad de dispositivo.

Auditoría crítica síncrona durable, cambios de grants atómicos con sus eventos. Si falla auditoría obligatoria, no entregar contenido protegido. Separar logs ops. Privilegios append-only, reconocer límite de DBA privilegiado.

Envelope: DEK segura por objeto/versión; AES-256-GCM; nonce único bajo clave, AAD estable ligada a recurso; ciphertext, DEK protegida, nonce, tag, keyVersion, aadVersion en BD; KEK externa vía KeyProvider; rotación de KEK verificable. No persistir plaintext reservado. No protege frente a control total del proceso con acceso a claves. Ver SECURITY.md.

## 5. Matriz mínima de pruebas
Todas en PoC aislada y con identidades/datos sintéticos. Mapear a UC, pilar, ASVS exacto y evidencia.
| ID | Escenario | Esperado |
|---|---|---|
| SEC-001 | Sin sesión en recurso protegido | 401 |
| SEC-002 | Consulta pública autenticada | `200` con DTO público. **VERIFICADO** por HTTPS, con Chrome en H2 y con cliente HTTPS en Oracle. [Evidencia inicial](../evidence/uc-01/SEC-002.md) · [G1 Oracle](../evidence/g1/ORACLE.md) |
| SEC-003 | Reservada sin autorización | `403` vacío para una sesión del mismo tribunal que carece del rol requerido. **VERIFICADO**. [Evidencia](../evidence/uc-02/SEC-003-004.md) |
| SEC-004 | Reservada autorizada | `200` con confirmación para lector del mismo tribunal. **VERIFICADO**. [Evidencia](../evidence/uc-02/SEC-003-004.md) |
| SEC-005 | Otro tribunal sin permiso | `403` vacío para lectores de otro tribunal. **VERIFICADO** en ambos cruces de fixtures. [Evidencia](../evidence/uc-02/SEC-003-004.md) |
| SEC-006 | Visualizador directo sin permiso | Denegado. **VERIFICADO**. `403` vacío en el enlace de contenido. [Evidencia](../evidence/g4/SEC-006-030.md) |
| SEC-007 | Operación administrativa sin autoridad | `403`. **VERIFICADO**. [Evidencia](../evidence/g4/SEC-006-030.md) |
| SEC-008 | Grant durante sesión activa | **VERIFICADO**. Acceso por causa sin relogin. [Evidencia](../evidence/uc-06/SEC-008-010.md) |
| SEC-009 | Grant expirado | **VERIFICADO**. `403` desde el instante de expiración. [Evidencia](../evidence/uc-06/SEC-008-010.md) |
| SEC-010 | Grant revocado | **VERIFICADO**. `403` tras el commit. [Evidencia](../evidence/uc-06/SEC-008-010.md) |
| SEC-011 | Auto-otorgamiento | Denegado. **VERIFICADO**. [Evidencia](../evidence/g4/SEC-006-030.md) |
| SEC-012 | Delegación fuera de alcance | Denegado. **VERIFICADO**. [Evidencia](../evidence/g4/SEC-006-030.md) |
| SEC-013 | Logout/revocación sesión | `401`. **VERIFICADO** para logout, inactividad de 15 minutos y revocación por `ADMIN_PERMISOS`. [Evidencia](../evidence/g4/SEC-006-030.md) |
| SEC-014 | Mutación sin CSRF válido | Denegada |
| SEC-015 | Campos no admitidos en DTO | Rechazados. **VERIFICADO**. [Evidencia](../evidence/g4/SEC-006-030.md) |
| SEC-016 | Identidad/rol/tribunal del cliente | No confiable. **VERIFICADO**. [Evidencia](../evidence/g4/SEC-006-030.md) |
| SEC-017 | Lectura directa BD sin claves | Cuenta H2 segregada observa ciphertext y DEK envuelta. **VERIFICADO**. [Evidencia](../evidence/uc-03/SEC-017-019.md) |
| SEC-018 | Integridad criptográfica inválida | `503` vacío ante etiqueta GCM alterada. **VERIFICADO**. [Evidencia](../evidence/uc-03/SEC-017-019.md) |
| SEC-019 | KeyProvider indisponible | `503` vacío con el sobre intacto. **VERIFICADO**. [Evidencia](../evidence/uc-03/SEC-017-019.md) |
| SEC-020 | Simulador sin grant | **VERIFICADO**. Ejemplo sintético y `403` en modo excepcional. [Evidencia](../evidence/uc-04/SEC-020-021.md) |
| SEC-021 | Simulador con grant excepcional | **VERIFICADO**. Fixture protegido por RIT, con auditoría, expiración y revocación. [Evidencia](../evidence/uc-04/SEC-020-021.md) |
| SEC-022 | Pesquisa sin rol auditor | `403` para sesión sin perfil, `401` sin sesión. **VERIFICADO**. [Evidencia](../evidence/uc-07/SEC-022-024.md) |
| SEC-023 | Pesquisa auditor | `200` con filtros y evento de consulta correlacionado y confirmado. **VERIFICADO**. [Evidencia](../evidence/uc-07/SEC-022-024.md) |
| SEC-024 | Auditoría crítica indisponible | `503` vacío para entrega y pesquisa, sin adjunto ni resultado. **VERIFICADO**. [Evidencia](../evidence/uc-07/SEC-022-024.md) |
| SEC-025 | Exceso límite solicitudes | `429` y recuperación de cupo. **VERIFICADO** en la PoC. [Evidencia](../evidence/b06/SEC-025-027.md#sec-025--límites-de-solicitudes) |
| SEC-026 | Renderizado de entrada no confiable | Seguro. **VERIFICADO** en JSON y en la interpolación de Angular. [Evidencia](../evidence/g4/SEC-006-030.md) |
| SEC-027 | Desafío criptográfico reutilizado | `403` tras el primer uso válido. **VERIFICADO** en la PoC. [Evidencia](../evidence/b06/SEC-025-027.md#sec-027--reutilización-del-desafío) |
| SEC-028 | Endpoint no inventariado | Deny default |
| SEC-029 | Cambio roles durante sesión | Reevaluación. **VERIFICADO**. [Evidencia](../evidence/g4/SEC-006-030.md) |
| SEC-030 | Administrador sin permiso lectura | Denegado. **VERIFICADO**. [Evidencia](../evidence/g4/SEC-006-030.md) |
| SEC-031 | Revocación concurrente | Semántica acordada |
| SEC-032 | Modificación auditoría por cuenta app | Modificación denegada con credenciales de la bitácora. **VERIFICADO**. [Evidencia](../evidence/uc-07/SEC-022-024.md) |
| SEC-033 | Rotación KEK | Reenvoltura y reapertura con la nueva KEK **VERIFICADAS** en H2 persistente de prueba. [Evidencia](../evidence/uc-03/SEC-017-019.md) |
| SEC-034 | Reinicio app | Recuperación de auditoría y de una delegación activa **VERIFICADA** tras reiniciar la aplicación con el volumen H2 de Compose. [Evidencia](../evidence/docker/ARRANQUE.md) |
| SEC-035 | Repositorio permisos indisponible | **VERIFICADO**. `503` vacío, auditoría durable de indisponibilidad y recuperación con la misma sesión. [Evidencia](../evidence/b08/SEC-035.md) |
| SEC-036 | Alta de causa pública | **VERIFICADO** en Oracle `UNIJUDPDB` el 2026-12-15T20:27:54Z. `consulta-demo` recibe `201` con tribunal de servidor y `409` si el RIT existe. Otro rol recibe `403`. El `503` sin bitácora no se repitió en este PDB. |
| SEC-037 | Alta de causa reservada | **VERIFICADO** en la misma corrida. `lector-civil` recibe `201` con clasificación `RESERVADA`. La consulta pública de ese RIT responde `404`. `consulta-demo` recibe `403`. |

Añadir comprobaciones de cookies, TLS, expiración absoluta/inactiva, fijación de sesión, no filtración de metadatos, permisos por propiedad, no secretos en logs, auditoría de denegaciones, concurrencia, límites y recuperación. Pruebas deterministas; integración con componentes reales. No eliminar pruebas fallidas ni sustituir evidencia real por mocks.

## 6. Herramientas propuestas (confirmar versiones y necesidad)
Spring Security/JCA, JUnit, Spring Security Test, Playwright, Testcontainers cuando corresponda, ArchUnit 1.5.1 en alcance de prueba, JaCoCo, PIT para motor de políticas, Semgrep (SAST), Dependency-Check o Trivy (SCA), Gitleaks (secretos), CycloneDX (SBOM), OWASP ZAP limitado al entorno autorizado, k6 para carga controlada, Micrometer y OpenTelemetry. Evitar duplicaciones y exponer endpoints operacionales solo bajo controles. Registrar configuración, riesgos, operación y aporte de cada dependencia. Si no están disponibles, registrar brecha y alternativa, no inventar ejecución.

## 7. Rendimiento y resiliencia
Objetivos iniciales propuestos, NO resultados: 1, 10, 25, 50 usuarios virtuales concurrentes; medir p50/p95/p99, CPU, memoria, authz, grants, crypto, auditoría, latencia API, errores, decisiones incorrectas y eventos críticos perdidos. p95 authz ≤25 ms, público ≤150 ms, reservado ≤250 ms, auditoría ≤30 ms, documento fixture 1 MB ≤500 ms. Registrar hardware, BD, tamaño, carga, duración, configuración y versión. Ajustar objetivos por entorno y documentar. Cero acceso indebido y cero pérdida de auditoría crítica en escenarios evaluados. Probar fallos de BD, permisos, claves, auditoría y reinicios. No desactivar controles para comparar.

## 8. Quality gates (propuestos)
1 Build reproducible; 2 arquitectura; 3 funcionalidad; 4 seguridad; 5 cadena de suministro; 6 resiliencia; 7 rendimiento; 8 documentación/operación.
- UC 7/7; pilares 9/9 evaluados; pruebas críticas 100% aprobadas; endpoints 100% inventariados; ASVS aplicable 100% evaluado (no equivale a aprobado); cero hallazgos altos/críticos abiertos relevantes; cero secretos versionados; cero controles sin evidencia o justificación.
- Objetivos de calidad de pruebas: ramas motor authz ≥90%, líneas módulos críticos ≥90%, mutation score motor ≥80%. No confundir cobertura con corrección. Registrar denominadores/exclusiones justificadas.
- Un fallo crítico bloquea aceptación aunque otros controles tengan alta madurez.

## 9. Documentación y evidencias
```
AGENTS.md
SECURITY.md
README.md
backend/
frontend/
tests/{e2e,security,performance,fixtures}/
infrastructure/
scripts/
docs/{discovery,architecture,security,api,operations,testing,performance,presentation}/
evidence/{unit-tests,integration-tests,e2e,security,performance,sbom,maturity}/
```
Entregables: arquitectura y flujos, THREAT-MODEL.md, ADR, ASVS-MATRIX.md, matriz control→implementación→prueba, inventario API/OpenAPI, catálogo eventos, manual de operación, riesgos residuales, registro IA, informe ejecutivo y guion. Cada evidencia incluye comando, resultado real, versión/commit, fecha UTC, entorno y archivo de reporte. Excluir secretos y datos protegidos.
Scripts reproducibles compatibles con PowerShell/Docker según entorno: bootstrap, start, stop, reset de fixtures aislados, verify, verify-security, performance, evidence, build, rotate-keys. No reset destructivo fuera de PoC.

Matriz: ID control, pilar, UC, amenaza, requisito ASVS exacto, implementación (archivo/método), prueba, evidencia, estado, fecha, versión, riesgo residual. Consultar fuentes oficiales; no inventar referencias.

Madurez por pilar y operación: 0 inexistente, 1 diseñado, 2 implementado, 3 verificado, 4 medido, 5 operable. Modelo interno propuesto, no certificación ni sistema de puntuación del concurso. Informe por fase: objetivo, requisitos, cambios, ADR, controles, comandos/pruebas reales, resultados, evidencia, riesgos, gates y próximas tareas.

## 10. Calendario tentativo
10–11 dic: descubrimiento, amenazas, diseño; 10–14 identidad; 11–15 autorización y cifrado; 14–16 auditoría y UI; 11–17 pruebas continuas; 16–17 rendimiento, revisión y documentación; 17 congelar versión y ensayar; 18 demo 15–25 min, otro integrante opera si posible. Priorizar controles obligatorios ante restricciones de tiempo; no sacrificar seguridad ni declarar completado lo pendiente.

## 11. Proyección
Extraer contratos y componentes transversales hacia UNIJUD Security Core, luego competencias Laboral/Civil/Familia/Penal. Integración MAO/APISIX/IdP/KMS/SIEM futura. Centralizar criterios, no imponer un único PDP remoto como punto único de fallo sin análisis.

## 12. Registro inicial de decisiones y progreso
- [x] Inspeccionar espacio de trabajo, herramientas y diez skills. [Diagnóstico](discovery/PROJECT-ASSESSMENT.md) e [inventario](discovery/TECHNOLOGY-INVENTORY.md).
- [x] Reconciliar la línea base del arranque reproducible Angular 22.3.0 y Spring Boot 4.0.10. [ADR](architecture/ADR-001-arranque-local.md) y [evidencia histórica](../evidence/uc-01/ARRANQUE-LOCAL.md).
- [x] Diseñar arquitectura inicial, fronteras STRIDE y trazabilidad. [Decisiones](architecture/ARCHITECTURE.md), [flujos](architecture/DATA-FLOW.md), [amenazas](architecture/THREAT-MODEL.md) y [matriz](security/ASVS-MATRIX.md).
- [x] Fijar Java 25 y ordenar el monolito en `features` y `shareds`. DA-03 queda cerrada para la PoC. [ADR-015](architecture/ADR-015-cortes-verticales.md) · [Evidencia](../evidence/discovery/ARQUETIPOS-2026-12-14.md)
- [ ] Validar con el equipo el monolito modular, el Oracle aislado ya elegido, la aprobación institucional del arquetipo, umbrales, estrategia de firma/dispositivo, semántica de revocación y autoridad del otorgante.
- [ ] Completar matriz ASVS y priorización de controles.
- [ ] Ejecutar fases, registrar resultados reales y preparar entrega.

Fuentes orientativas a consultar: https://owasp.org/www-project-application-security-verification-standard/ ; https://owasp.org/www-project-api-security/ ; https://cheatsheetseries.owasp.org/ ; https://csrc.nist.gov/ ; https://cyclonedx.org/ ; https://slsa.dev/ . Verificar versiones y requisitos aplicables al iniciar.

## 13. Backlog y ejecución por cortes

P0 cubre todos los UC obligatorios. El orden responde a dependencias de seguridad. P1 acompaña la integración y el cierre. Los objetivos y fechas siguientes son propuestas del plan.

| Orden | Prioridad y fecha objetivo | Dependencia | Trabajo y salida verificable | Skill principal | Estado inicial |
| --- | --- | --- | --- | --- | --- | --- |
| B01 | P0 · 10 dic | Fuentes vigentes y árbol local | Diagnóstico, inventario, brechas, STRIDE, decisiones, backlog, matriz y gates. | orchestrator, architecture, devsecops y evidence | **VERIFICADO** |
| B02 | P0 · 10–11 dic | B01 y arranque TLS existente | Autenticación normal por formulario, sesión opaca, consulta REST protegida y evidencia de SEC-001/002, CSRF, logout y vigencia. Confirmar proyección pública y registrar límites de identidad. | identity-api y verification | **VERIFICADO EN POC**. Catálogo público de cuatro campos, inactividad y revocación en SEC-013. [Evidencia](../evidence/g4/SEC-006-030.md) |
| B03 | P0 · 11–14 dic | Identidad de B02, control por causa de UC-02 y bitácora de B05 | Políticas de servidor, grants por causa, delegación temporal UC-06 y revocación/expiración UC-05. | authorization y verification | **VERIFICADO** en la PoC. [Evidencia](../evidence/uc-06/SEC-008-010.md) |
| B04 | P0 · 12–15 dic | Autorización de UC-02 y DA-07. Integrar B05 antes de entregar contenido. | Envelope para UC-03, fixture protegido mínimo, integridad, rotación y demostración con cuenta de BD segregada. | cryptography y verification | **VERIFICADO** para cifrado y descifrado autorizado dentro del servidor. [Evidencia](../evidence/uc-03/SEC-017-019.md) |
| B05 | P0 · 12–16 dic | UC-02, B04 y DA-08. Grants dependen de B03. | Entrega reservada condicionada a bitácora durable, catálogo, identificador de solicitud y pesquisa por rol, filtros y auditoría de la consulta. | audit y verification | **VERIFICADO** para entregas y pesquisas. Integración transaccional con grants pendiente de B03. [Evidencia](../evidence/uc-07/SEC-022-024.md) |
| B06 | P0 · 14–16 dic | B03–B05 y DA-04/06 | Habilitar UC-02 y UC-04 integrados, límites, posesión según bases, simulación y acceso excepcional revocable. | identity-api, authorization y verification | **VERIFICADO EN POC**. [Evidencia](../evidence/b06/SEC-025-027.md) |
| B07 | P1 · 10–17 dic | Desde B02, ampliación por corte | Inventario exhaustivo de API, SBOM, análisis local SAST/SCA/secretos, trazabilidad ASVS y evidencia positiva y negativa. | devsecops, verification y evidence | **EN PROGRESO**. G5 local y T11 verificados para el corte bajo ADR-012. Quedan el desglose ASVS por requisito y la primera ejecución remota con el criterio nuevo. [Evidencia](../evidence/g5/G5-ALCANCE-2026-12-11.md) |
| B08 | P1 · 16–17 dic | B03–B06 ejecutables | Medir flujo público y reservado desde un usuario, repetir y aumentar según recursos. Fallos controlados de identidad, permisos, BD, claves y auditoría. | performance y verification | **MEDICIÓN Y SEC-035 VERIFICADOS**. G7 cerrado para la PoC de 1 y 10 sesiones. [Informe](../evidence/g7/PERFORMANCE-REPORT.md) |
| B10 | P1 · 14 dic | B01 y ADR-011 | Java 25 y cortes `features`/`shareds` en el mismo JAR. Router de Angular. Sin librería institucional, mensajería ni microfrontend. | architecture, identity-api y verification | **IMPLEMENTADO**. Suite de 88 pruebas en Temurin 25.0.5.1 y build del front con salida 0. Faltan el recorrido en el navegador, la imagen nueva y la revisión independiente. [ADR-015](architecture/ADR-015-cortes-verticales.md) |
| B09 | P1 · 17–18 dic | Gates evaluados y artefacto congelado | Manual, riesgos, informe ejecutivo, registro IA, ensayo con otro integrante y demo 15–25 min. Aceptación humana. | evidence y orchestrator | **PENDIENTE** |

### Criterios de aceptación por caso de uso

| UC | Resultado requerido |
| --- | --- |
| UC-01 | Sesión válida obtiene `200` con metadatos públicos acordados. Sin sesión obtiene `401`. Un RIT inválido o inexistente devuelve estado controlado y sin datos. |
| UC-02 | Una identidad autorizada accede al alcance permitido. Las demás reciben la denegación o proyección acordada, sin revelar datos identificables. |
| UC-03 | Cuenta de mantenimiento de BD observa ciphertext. El servidor verifica integridad tras autorización y registra auditoría durable antes de responder. Fallo de claves o integridad deniega. |
| UC-04 | El soporte usa datos sintéticos por defecto. El modo excepcional exige grant de administrador con alcance, motivo/ticket y TTL, auditado y revocable. |
| UC-05 | Logout invalida servidor. Sesiones y grants vencidos o revocados no conceden acceso en solicitudes posteriores. |
| UC-06 | B concede a A lectura temporal por recurso cuando tiene autoridad. Cada API aplica alcance y vigencia actual. |
| UC-07 | Solo auditor pesquisa por usuario/fecha, IP, dispositivo, acción y resultado. La consulta genera evento y acota resultados. |
| UC-08 | **VERIFICADO** en Oracle `UNIJUDPDB` el 2026-12-15T20:27:54Z. `CONSULTA` registra una causa pública de su tribunal. El cliente no elige tribunal. Sin rol o sin CSRF responde `403`. Un campo extra responde `400`. El RIT ocupado responde `409`. El `503` sin bitácora no se repitió en este PDB. |
| UC-09 | **VERIFICADO** en la misma corrida. `LECTOR_RESERVADO` registra una causa `RESERVADA` de su tribunal. La consulta pública de ese RIT responde `404`. El alta no crea el documento cifrado. |

### Ocho Quality Gates

| Gate | Regla de aprobación | Estado de la línea base |
| --- | --- | --- |
| G1 Build | Herramientas y dependencias fijadas, build y arranque ejecutables desde una instalación limpia, reporte más hash del artefacto. | **VERIFICADO** para dos instalaciones limpias del 11/12, con Temurin 21, y UC-01 por HTTPS contra un PDB Oracle 19c nuevo. Los dos JAR y el desplegado tuvieron el mismo SHA-256. Esa prueba no se repitió con Temurin 25.0.5.1+2. La creación de una CDB nueva con Compose agotó la espera de 15 minutos y queda pendiente. [Evidencia G1](../evidence/g1/ORACLE.md) · [ADR-009](architecture/ADR-009-oracle-runtime.md) |
| G2 Arquitectura | Límites y decisiones revisados, pruebas de separación y dependencias, flujos críticos con invariantes explícitas. | **VERIFICADO EN POC** para las prohibiciones. El 14/12, `ModuleBoundariesTest` pasó 15 reglas en Java 25 sobre `features` y `shareds`. La evidencia publicada de G2 sigue siendo la del 11/12, con 13 reglas y Java 21. Faltan la revisión independiente del reorden y la aprobación formal del equipo. [ADR-015](architecture/ADR-015-cortes-verticales.md) · [Corrida del 14/12](../evidence/discovery/ARQUETIPOS-2026-12-14.md) · [Evidencia del 11/12](../evidence/g2/ARQUITECTURA.md) |
| G3 Funcionalidad | UC 7/7 con aceptación positiva y negativa en PoC aislada. | **VERIFICADO EN POC** para los criterios de UC-01 a UC-07. El catálogo público de la PoC es `rit`, `tipoProcedimiento`, `tribunal` y `estado`. [Casos](../evidence/g4/SEC-006-030.md) |
| G4 Seguridad | Pilares 9/9 evaluados, pruebas críticas 100 %, API inventariada, ASVS aplicable evaluado y cero hallazgos altos/críticos abiertos en alcance. | **VERIFICADO EN POC** para SEC-001 a SEC-035, 21 identificadores ASVS exactos y los escenarios probados de logs. Siguen abiertos los requisitos representados solo por capítulo. Los avisos altos de Jetty siguen abiertos en G5, fuera del runtime. [Evaluación inicial](../evidence/g4/ASVS-EXACTOS.md) · [Cookies](../evidence/g4/ASVS-COOKIES.md) · [Logs](../evidence/g4/GAP-LOG-SECRETS.md) |
| G5 Suministro | Inventarios completos, escaneos vinculados al corte, revisión de SAST, cero secretos y cero altos/críticos en alcance. Los pendientes de clasificación impiden aprobar. Las herramientas auxiliares solo se excluyen del bloqueo si se demuestra aislamiento. | **NO EVALUADO para el estado actual**. La evidencia disponible corresponde a cortes del 11/12 y no cubre los cambios posteriores, Java 25.0.5.1+2, las imágenes actuales ni el árbol local actual. La última entrada de progreso confirma que la evaluación de G5 para las nuevas imágenes permanece pendiente. Los resultados históricos se conservan como evidencia acotada, no como verificación vigente. Para evaluar este corte se deben repetir build reproducible, SBOM, OSV/SCA, SAST, Gitleaks, Trivy, resolución de plugins y distribución Maven, con manifiesto y hash del artefacto actual; cualquier hallazgo alto/crítico o pendiente de clasificación bloquea. La ejecución remota y la revisión independiente siguen pendientes. [ADR-012](architecture/ADR-012-alcance-g5.md) · [Evidencia histórica](../evidence/g5/G5-ALCANCE-2026-12-11.md) · [Estado operativo](PROGRESS.md) |
| G6 Resiliencia | Dependencias críticas indisponibles impiden liberar reservado y reinicio preserva el estado durable. Cero pérdida de eventos críticos en escenarios evaluados. | **VERIFICADO EN POC**. El fallo de identidad bloquea nuevos inicios de sesión. El fallo documental bloquea ambas entregas con `503` vacío y auditoría correlacionada. La evidencia incluye los fallos de permisos, KEK y escritura de auditoría y la persistencia tras reinicio. [Evidencia G6](../evidence/g6/RESILIENCIA.md) |
| G7 Rendimiento | Objetivos calibrados por entorno con p50/p95/p99, recursos y errores. Cero decisiones incorrectas en la muestra y sin desactivar controles. | **VERIFICADO EN POC** con 1 y 10 sesiones y adjunto de 1 MiB. Mayor p95 por lote de 13,46 ms público, 83,90 ms reservado, 13,03 ms autorización y 16,13 ms auditoría. Cero errores y cero eventos faltantes en 640 operaciones. [Informe](../evidence/g7/PERFORMANCE-REPORT.md) |
| G8 Operación | Manual, evidencia y guion permiten que otro integrante arranque, pruebe y explique. Registrar riesgos y revisión independiente. | **EN PROGRESO**. Guía local existente. La [guía rápida](operations/GUIA-RAPIDA.md) cubre Docker, el front, el back, la carga de tablas y Temurin 25.0.5.1+2. El ensayo con otro integrante sigue pendiente. |

El 11/12/2026 se retomó B09 con un guion de 20 minutos. El ensayo con otro integrante, la verificación en la versión final por HTTPS y la aceptación humana quedan pendientes. [Guion](operations/DEMO.md)

La evaluación distingue seguridad funcional, arquitectura, infraestructura, dependencias de runtime, cadena de construcción y herramientas auxiliares. G5 aplica su criterio al artefacto y al circuito de construcción. Los UC, los requisitos exactos y las pruebas de arquitectura, resiliencia y operación conservan sus gates y sus criterios de evidencia. [Matriz de dominios y decisión](architecture/ADR-012-alcance-g5.md)

Un fallo crítico mantiene bloqueada la aceptación. No se compensa con otros resultados. Los objetivos de cobertura y mutación de la sección 8 se aplican al motor y a los módulos críticos cuando estén implementados.

## 14. Corte de identidad y SEC-002

El 10/12/2026, **SEC-002 quedó VERIFICADO**. Una sesión válida recibió `200` para el RIT sintético `C-100-2026`, tanto en integración con componentes reales como en Chrome sobre el JAR servido por HTTPS. Sin sesión y tras cerrar sesión, la API devolvió `401`. El build ejecutó nueve pruebas con cero fallos, errores u omisiones. [Evidencia con SHA-256, entorno y reproducción](../evidence/uc-01/SEC-002.md)

El corte verifica SEC-001, SEC-002, SEC-014, SEC-028 y la parte de logout de SEC-013. Además comprueba renovación de identificador, cookie restringida, expiración absoluta y límite de login. La configuración inicial usa una cuenta sintética, PBKDF2 y sesiones de 15 minutos de inactividad y ocho horas de duración absoluta. [Decisión de sesión](architecture/ADR-002-sesion-local.md) · [Inventario HTTP](api/INVENTARIO.md)

UC-01 queda **VERIFICADO** para el catálogo de la PoC: `rit`, `tipoProcedimiento`, `tribunal` y `estado`. Sin sesión responde `401`, un RIT inválido `400` y un RIT inexistente `404` sin metadatos. La inactividad y la revocación administrativa quedaron cubiertas en SEC-013. El login exige TOTP además de la clave. [ADR-010](architecture/ADR-010-mfa-totp.md). El IdP institucional sigue pendiente. [Casos](../evidence/g4/SEC-006-030.md) · [Progreso](PROGRESS.md)

## 15. Corte UC-02 por rol y tribunal

El 10/12/2026 quedaron **VERIFICADOS** SEC-003, SEC-004 y SEC-005. Con sesión válida, la API consulta rol, tribunal y clasificación en H2 para cada solicitud. El lector del tribunal correspondiente obtiene `200` con confirmación. Una sesión sin rol adecuado, de otro tribunal o que consulta un RIT válido ajeno al catálogo restringido obtiene `403` vacío. [Política aplicada](architecture/ADR-003-autorizacion-causa-reservada.md) · [Evidencia con SHA-256 y reproducción](../evidence/uc-02/SEC-003-004.md)

Las 15 pruebas de integración pasaron y Chrome reprodujo la matriz por HTTPS. La revisión independiente confirmó la precedencia de la clasificación reservada frente a una proyección pública del mismo RIT. La suite verificó además el cambio de rol sin renovar la sesión y la denegación ante indisponibilidad del repositorio. B03 continúa abierto por grants y revocación concurrente. La entrega de contenido reservado depende de B04 y B05. [Progreso](PROGRESS.md)

## 16. Corte criptográfico de UC-03

El 10/12/2026 quedaron **VERIFICADOS** SEC-017, SEC-018 y SEC-019. `documento_reservado` contiene ciphertext AES-256-GCM y DEK envuelta con AES-KW. La KEK versionada se obtiene del `KeyProvider` fuera de H2. El servidor autoriza por rol y tribunal antes de acceder al sobre, autentica el descifrado y devuelve `204` vacío. La falta de KEK o un fallo de integridad devuelve `503` vacío. [Decisión de cifrado](architecture/ADR-004-cifrado-envelope.md) · [Evidencia con SHA-256 y reproducción](../evidence/uc-03/SEC-017-019.md)

Las 24 pruebas pasaron. La integración usó una cuenta de BD segregada y comprobó que el sobre permaneció intacto durante SEC-019. La prueba de rotación reabrió H2 persistente con solo la nueva KEK. Chrome verificó el flujo por HTTPS y las denegaciones por rol, tribunal y sesión. [Operación y rotación](operations/ROTACION-KEK.md)

En el corte criptográfico, la verificación respondía con un estado. La entrega reservada se integró después con B05 y SEC-024. [Progreso](PROGRESS.md)

## 17. Auditoría durable y UC-07

El 10/12/2026 quedaron **VERIFICADOS** SEC-022, SEC-023 y SEC-024. La cuenta escritora solo agrega eventos y la cuenta lectora solo los consulta en un archivo H2 separado. La entrega autentica el sobre y espera la confirmación de su evento antes de devolver `200`. Una falla de auditoría devuelve `503` vacío. La pesquisa comprueba el perfil auditor vigente antes de convertir filtros, registra la consulta antes de entregar resultados y permite filtrar por usuario, fecha, IP, dispositivo sintético, acción y resultado. [ADR-005](architecture/ADR-005-bitacora-durable.md) · [Catálogo](security/AUDIT-EVENT-CATALOG.md)

Pasaron **30 pruebas**. Se verificaron los privilegios de la bitácora y se recuperó por HTTPS el mismo evento después de reiniciar el proceso. UC-07 y la entrega sintética de UC-03 quedan **VERIFICADOS** para este corte. Los eventos atómicos de grants dependen de la implementación de B03. La retención y el dispositivo del entorno compartido siguen pendientes de DA-08. [Evidencia y huella del JAR](../evidence/uc-07/SEC-022-024.md) · [Guía de arranque](operations/AUDITORIA-LOCAL.md)

## 18. Delegaciones temporales de B03

UC-05 y UC-06 usan grants por RIT con vigencia exclusiva en el extremo de expiración, revocación idempotente y reevaluación de rol y tribunal en cada solicitud. El alta y la revocación comparten una transacción H2 con sus eventos de auditoría. [Semántica](architecture/ADR-006-delegaciones-temporales.md) · [API](api/INVENTARIO.md)

El 10/12/2026 quedaron **VERIFICADOS** SEC-008, SEC-009 y SEC-010. Pasaron 36 pruebas. Se probó la denegación posterior al vencimiento y a la revocación con la sesión aún activa, la revocación concurrente con un solo evento y el rollback de ambas mutaciones cuando falla la bitácora. [Evidencia](../evidence/uc-06/SEC-008-010.md)

## 19. Simulación y acceso excepcional de UC-04

Soporte recibe el ejemplo sintético por defecto. El modo excepcional requiere un grant administrativo para el RIT, en el mismo tribunal, con motivo, ticket y vigencia de hasta 30 minutos. El servidor comprueba la vigencia y los perfiles al atender la solicitud y confirma `SIMULATION_ACCESS` antes de entregar el adjunto sintético. [Política](architecture/ADR-007-simulacion-excepcional.md) · [API](api/INVENTARIO.md)

UC-04, SEC-020 y SEC-021 quedan **VERIFICADOS** en la PoC. Pasaron 38 pruebas. La prueba de posesión del entorno compartido sigue pendiente en B06. [Evidencia](../evidence/uc-04/SEC-020-021.md)

### Corte B06

Se integró la prueba de posesión Ed25519 de un solo uso en las descargas de UC-02 y UC-04. SEC-025 y SEC-027 quedaron verificados con datos sintéticos y 40 pruebas aprobadas. DA-06 conserva el alta, recuperación y atestación de credenciales del entorno compartido. SEC-035 permanece como prueba de resiliencia. [Evidencia](../evidence/b06/SEC-025-027.md) · [ADR-008](architecture/ADR-008-posesion-local.md)

### Corte B08

Se midieron 640 operaciones sintéticas por HTTPS en dos corridas con 1 y 10 sesiones, cero errores y 320 de 320 eventos de entrega correlacionados. Los p95 de extremo a extremo fueron 2,779–3,772 ms para la consulta pública y 49,542–240,601 ms para la reservada. SEC-035 se verificó con fallas reales acotadas de H2 en perfiles y grants y recuperación con la misma sesión. Pasaron 42 pruebas de la suite reproducible. G7 sigue abierto por la variación de autorización y auditoría y por el objetivo con 1 MB. [Rendimiento](../evidence/b08/PERFORMANCE-REPORT.md) · [SEC-035](../evidence/b08/SEC-035.md)

### Cierre G7

La línea base con 1 MiB reprodujo los picos. La lectura de grants concentró el tiempo de autorización más alto. Con reutilización de conexiones del escritor, el mayor p95 por lote de autorización bajó de 215,61 a 13,03 ms y el de auditoría de 35,80 a 16,13 ms. Los dos ensayos posteriores cumplieron los objetivos a 1 y 10 sesiones, con permisos reevaluados y escritura durable antes de cada entrega. La suite aprobó 43 pruebas. Las cargas de 25 y 50 sesiones quedan como ampliación de capacidad. [Datos, método y resiliencia](../evidence/g7/PERFORMANCE-REPORT.md)

### Cierre G6

Con una falla inyectada en el proveedor de identidad local, el inicio de sesión y la descarga desde la sesión anónima devolvieron `401` vacío. Al restaurar el proveedor, un nuevo login recuperó el acceso. Al dejar temporalmente indisponible la tabla documental de H2, la verificación y ambas descargas devolvieron `503` vacío. Las dos solicitudes de descarga registraron `UNAVAILABLE` y ningún `RELEASE_AUTHORIZED`. Al restaurar la tabla, las mismas sesiones volvieron a descargar. La verificación de identidad cubre el login local y preserva la semántica de las sesiones ya emitidas. [Evidencia y reproducción](../evidence/g6/RESILIENCIA.md)

### Corte G5

Se generaron SBOM CycloneDX de Angular, backend empaquetado, classpath de pruebas y Observatorio. OSV consultó 498 coordenadas con cero avisos y comprobó una coordenada positiva externa a la PoC. Gitleaks detectó el fixture positivo y no generó coincidencias en 180 archivos ni en el JAR. Semgrep encontró dos concatenaciones de constantes con parámetros JDBC enlazados. G5 queda verificado para el artefacto y árbol locales. El historial Git, el sistema operativo de la imagen y CI quedan pendientes con alcance explícito. [Resultados, comandos y pendientes](../evidence/g5/G5-SUMINISTRO.md)

### Ampliación de G5

Trivy halló tres incidencias altas de CVE-2026-136270 en los paquetes glibc de la imagen final. OSV examinó 691 coordenadas y documentó 40 avisos en dependencias de plugins, diferenciando los objetivos ejecutados de los solo resueltos. GitHub Actions quedó configurado con bloqueo por hallazgos y conservación de evidencia. Se validó el evaluador negativo local y un control histórico positivo sobre un repositorio sintético. El proyecto sigue sin metadatos Git disponibles para comprobar su historial real. [Imagen, plugins, comandos y pendientes](../evidence/g5/G5-AMPLIACION.md)

### Remediación de G5

Se fijó glibc `2.39-0ubuntu8.13` en sus tres paquetes instalados y se corrigieron las dependencias de los plugins que ejecuta `clean verify`. Los builds Linux y Windows aprobaron 45 pruebas cada uno. Trivy ya no reporta CVE-2026-136270 ni avisos altos o críticos en Ubuntu. OSV no encontró avisos en los plugins activos y Gitleaks obtuvo cero coincidencias en el árbol y el JAR final. El evaluador sigue bloqueando por avisos de plugins fuera del ciclo e historial pendiente. La biblioteca Plexus de la distribución Maven también requiere remediación. [Build, SBOM, escaneos y pendientes](../evidence/g5/G5-REMEDIACION.md)

### Actualización de Maven y plugins fuera de clean verify

Se fijó Maven 3.9.16 con Plexus Utils 3.6.1 en Windows y Docker. Se actualizó Plexus en `install` y `deploy`, y Site pasó a 3.22.0 con BeanUtils y jsoup corregidos. El build Linux aprobó 45 pruebas, y en Windows se verificaron la instalación, la publicación en un repositorio `file://` aislado y la generación estática de Site en modo offline. Trivy mantuvo cero altas o críticas. De 687 coordenadas en OSV quedaron dos avisos altos de Jetty en Site y uno de Guava en la distribución Maven. El gate conserva el bloqueo junto al historial Git y la ejecución remota de CI. [Inventarios, comandos y evidencia](../evidence/g5/G5-TOOLCHAIN.md)

### Casos de G3 y G4

El 10/12/2026 a las 22:43 UTC-3, `mvn -B -ntp -f backend/pom.xml test` terminó con salida 0: 55 casos, 54 aprobados, 0 fallos, 0 errores y 1 omitido. Quedaron verificados SEC-006, SEC-007, SEC-011, SEC-012, SEC-013, SEC-015, SEC-016, SEC-026, SEC-029 y SEC-030. UC-01 y UC-02 quedan declarados verificados para los criterios de la PoC. [Evidencia](../evidence/g4/SEC-006-030.md)

El 11/12/2026 a las 15:32 UTC, la misma suite terminó con salida 0: 74 pruebas, 0 fallos, 0 errores y 1 omitida. Los 17 identificadores ASVS exactos citados en la matriz quedaron evaluados como cumplimiento de la PoC. Las exportaciones por GET exigen metadatos `Sec-Fetch` del mismo origen. El conector solo habilita TLS 1.2 y TLS 1.3, y negocia 1.3 cuando el cliente ofrece ambas. [Evaluación](../evidence/g4/ASVS-EXACTOS.md)

## 20. Java 25 y cortes verticales

El 14/12/2026 el corte quedó **IMPLEMENTADO**. El monolito compila con Temurin `25.0.5.1+2` y Spring Boot 4.0.10. Los adaptadores HTTP viven en `features` y la sesión, la decisión, el sobre, la bitácora, el motor JDBC y el RIT viven en `shareds`. Angular 22.3 usa el router dentro del mismo JAR. DA-03 queda cerrada para la PoC. La plataforma del arquetipo institucional no se adoptó. [ADR-015](architecture/ADR-015-cortes-verticales.md)

`mvn -B -ntp -f backend/pom.xml test` terminó a las 16:00:52 UTC con salida 0: 88 pruebas, 0 fallos, 0 errores y 1 omitida. `npm run build` terminó a las 15:58:12 UTC. No se recorrió el navegador porque no había servidor en `127.0.0.1:8443`. La imagen no se reconstruyó. Falta revisión independiente. [Evidencia](../evidence/discovery/ARQUETIPOS-2026-12-14.md)

Siguiente acción, en este orden: levantar `127.0.0.1:8443` y recorrer inicio de sesión, consulta pública, denegación reservada y cierre de sesión; reconstruir la imagen y repetir G5, incluido el pin de `libc6`; revisión independiente del reorden; después, el ensayo de B09. El validador del observatorio sigue detenido en `SEC-036` porque su estado `IMPLEMENTADO` no está entre los resultados que ese script acepta.

## 21. Operación por componente y plataforma

Corte de operabilidad del 14/12/2026. Los modos Docker y Local comparten selector y ciclo de vida. El backend conserva el origen HTTPS integrado, y el servidor Angular y el observatorio tienen entradas autónomas. Prioridad de verificación: levantar Oracle y el backend, comprobar ruta HTTPS y proxy, comprobar independencia y registrar RUN-01 a RUN-18. G1–G8 conservan sus criterios y la cobertura funcional UC-01 a UC-07 se evalúa con sus pruebas específicas. La aceptación humana sigue pendiente. [Guía Rápida](operations/GUIA-RAPIDA.md) · [Matriz de ejecución](../evidence/run/VALIDACION.md)

## 22. Plan de cierre del corte Oracle aislado

Objetivo para el 18/12/2026. El responsable de cada fila conserva el comando, UTC, entorno, versión, SHA del árbol o artefacto, resultados positivos y negativos y limitaciones. Después de cada corte se actualizan la matriz, el plan y la instantánea del Observatorio.

| Orden | Trabajo y responsable | Criterio de cierre |
|---|---|---|
| 1 · Inventario y limpieza | Desarrollo inventaría perfiles, dependencias, migraciones, fixtures, scripts, documentación y archivos candidatos a retiro. Comprueba referencias desde CI, Compose, empaquetado, operaciones y enlaces del Observatorio. | Lista revisada de archivos con propósito, sustituto o motivo de baja. Preservar evidencia histórica auténtica con su entorno identificado en un archivo de auditoría separado. |
| 2 · Oracle como único motor | Backend y DBA migran primero las pruebas y fixtures que usan H2 a una PDB Oracle 19c sintética y reproducible. Después retiran driver, perfiles, dialectos, scripts y rutas obsoletas. Actualizan README, guías, ADR vigentes y catálogo. | Búsqueda sin referencias H2 en código, configuración y documentación operativa vigente. En una instalación limpia pasan las pruebas sobre Oracle, el SBOM excluye el driver retirado y se conservan las pruebas de denegación, aislamiento y rollback. |
| 3 · Legibilidad y regresión | Desarrollo elimina los candidatos comprobados, simplifica código duplicado y comenta invariantes de autorización, transacciones y claves. Verificación reconstruye frontend, JAR e imagen con Java 25 y estructura features/shareds. | Build reproducible, enlaces y comandos vigentes, pruebas de arquitectura y recorrido HTTPS de login, consulta pública, denegación reservada y logout. |
| 4 · Gates del proyecto | QA contrasta cada criterio obligatorio G1–G8 con el SHA evaluado. Prioriza G3 (ejecutar y documentar UC-08/09), G5 (SBOM y escaneos de la imagen nueva bajo ADR-012) y G8 (ensayo por otro integrante y aceptación registrada). Reconciliar SEC-036 con ejecución real y comprobar el validador. | Ocho resultados reproducibles con fecha, alcance y evidencia. Repetir los controles afectados por la migración aun si la instantánea anterior los aprobaba. |
| 5 · Pilares y madurez | Arquitectura y QA trazan objetivo, control, caso negativo, evidencia y brecha de cada pilar A–I. Prioridades observadas: cifrado 3→4, operabilidad 3→5, calidad de pruebas 3→4 y gobernabilidad arquitectónica 1→3. | Cumplir las reglas acumulativas por dimensión, con mediciones específicas, operación por otro integrante, revisión y actas donde correspondan. Mantener o superar los objetivos ya alcanzados al repetir el corte Oracle. |
| 6 · Custodia y vertical Transit | Seguridad coordina cinco custodios con umbral tres, dos destinos independientes y responsables de restauración. Después prueba canario restaurado, firma y activa v1. Backend y DBA ejecutan escritura, lectura autorizada, denegación antes de decrypt, fallo cerrado, concurrencia y rewrap a v2. | Cada versión usada tiene restauración verificada. Se comprueba conservación de IV/ciphertext, lectura histórica e idempotencia en Oracle y OpenBao reales. La ceremonia depende de disponibilidad humana confirmada. |
| 7 · Recuperación, métricas y evidencia | Continuidad restaura RMAN y Raft en destinos nuevos, reconcilia permisos y verifica el corpus completo. QA mide RPO, RTO, latencias y errores. Documenta cada prueba criptográfica existente o faltante E01–E28 en la matriz y enlaza resultados sanitizados desde el Observatorio. | Informe reproducible por ID, cinco gates CRYPTO con resultado sustentado, cobertura por versión y decisión Go/No-Go. Los casos sin ejecución permanecen pendientes o bloqueados. |

Los trabajos 1–5 pueden avanzar mientras se organiza la custodia. En paralelo a ellos se debe reconciliar desde ahora el índice criptográfico con las pruebas JCA y las evidencias de Oracle y TLS ya disponibles. La restauración conjunta y la aceptación humana determinan si el hito permite cerrar el alcance completo.

[Quality gates](http://localhost:4173/#/gates) · [Pilares](http://localhost:4173/#/pilares) · [Madurez](http://localhost:4173/#/madurez) · [Índice criptográfico](../evidence/crypto/evidence-index.json) · [Runbook de continuidad](crypto/continuidad.md)

## 23. Hardening Java y OpenBao Transit

El corte UC-03 incorpora aprobación firmada v2 y pin Oracle inicialmente cerrado. El contrato de generación de DEK se prueba en OpenBao 2.7.3 aislado. En Oracle 19c aislado se verifica rechazo cerrado y timeout entre sesiones. Las pruebas UC-02 y UC-07 preceden a la habilitación del nuevo vertical. El paso 6 del plan Oracle continúa **BLOQUEADO** por restauración conjunta, respaldo Oracle/SCN y segunda copia independiente. La escritura de negocio permanece en NO-GO. [Plan de remediación](security/crypto/PLAN-REMEDIACION.md) · [Matriz](security/crypto/MATRIZ-PRUEBAS.md)

## 25. Contrato de API continuo

**EN PROGRESO.** El inventario narrativo sigue en [INVENTARIO.md](api/INVENTARIO.md). La fuente normativa del verificador es [endpoints.approved.json](api/endpoints.approved.json). [ADR-016](architecture/ADR-016-contrato-api.md) fija la generación OpenAPI 3.0.3 desde el registro MVC, sin publicar un endpoint de documentación. El comando es `pwsh -NoProfile -ExecutionPolicy Bypass -File scripts/verify-api-contract.ps1`. Una salida distinta de cero significa divergencia bloqueante, no un control verificado. La expiración y la revocación de un grant después de un alta exitosa siguen **BLOQUEADAS** por el `503` de la matriz negativa del 17 de diciembre.

## 24. Conciliación y aprovisionamiento del 15/12/2026

La revisión operacional cotejó once artefactos y dieciséis piezas RMAN. CR-DR01 queda PARTIAL por Raft/KEK v1 y RMAN del proveedor anterior recuperados. La recuperación del corpus Transit sigue pendiente. El plan prioriza aprovisionamiento idempotente de CRYPTOPDB, identidades de migración y runtime separadas, auditoría y permisos efectivos. Después se integra Agent y se revisa el bootstrap sintético con autoridad de laboratorio diferenciada. La activación operativa permanece cerrada y el Observatorio conserva NO APTO. [Conciliación y orden de ejecución](security/crypto/CONCILIACION-OPERACIONAL-2026-12-15.md)
