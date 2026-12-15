# Inventario — línea base 1.0 sobre la PoC existente

Inspección de solo lectura del 15-12-2026. No se abrió sesión SQL, no se llamó a la API de OpenBao y no se reejecutó Maven, Angular ni la suite E2E. Los estados **VERIFICADO** de este documento son los que ya constan en evidencias del repositorio. No se declara cumplimiento ASVS ni aptitud de producción.

## Referencia de código

- Rama `main`, commit `e2425a849f93319622da2125bc97b80c1c039bde` (2026-12-15 10:15 -0300): «Consolida los cortes verticales y deja operativo el runtime Oracle, TOTP y el laboratorio criptográfico.»
- El árbol de trabajo ya estaba sucio antes de este inventario. No se revirtieron esos cambios. Quedan modificados, entre otros, `docs/PROGRESS.md`, piezas del laboratorio criptográfico y `evidence/crypto/evidence-index.json`. Quedan sin seguimiento, entre otros, `evidence/crypto/oracle/cryptopdb-provision-2026-12-15.json`, `evidence/crypto/oracle/spring-agent-oracle-2026-12-15.json` y `scripts/crypto-lab/AgentOracleProbe.java`.
- Paquete aprobado copiado a `docs/security-baseline/`. Las huellas de `SHA256SUMS.txt` coinciden con los archivos copiados. El `AGENTS.md` de la raíz, `SECURITY.md` y `docs/BASES-CONCURSO.md` no se reemplazaron. El `AGENTS.md` del paquete queda subordinado, dentro de esta carpeta.

## Qué no se inspeccionó en vivo

Estado de `UNIJUDPDB`, de `CRYPTOPDB` y del clúster OpenBao en el momento de esta lectura. La configuración criptográfica se tomó del código, de los HCL y de las evidencias ya escritas. No hay tokens, shares ni contraseñas en este inventario.

## Stack que se conserva

| Pieza | Versión y ruta |
|---|---|
| Backend | `cl.unijud.poc:unijud-poc`, Spring Boot 4.0.10, Java 25, Flyway 13.13.0, `ojdbc11`. `backend/pom.xml` |
| Frontend | Angular 22.3.0, Node declarado 24.24.0. `frontend/package.json` |
| Arranque | `start.ps1` con modo Local o Docker y componente Backend, Frontend, Observatory o All |
| Oracle de la PoC | Imagen `${ORACLE_19C_IMAGE}`, documentada como `container-registry.oracle.com/database/enterprise:19.3.0.0`. PDB `UNIJUDPDB`. Cuentas del legado: `UNIJUD_APP`, `AUDIT_OWNER`, `AUDIT_WRITER`, `AUDIT_READER` |
| OpenBao | `quay.io/openbao/openbao:2.7.3` fijada por digest en `infra/crypto-poc/compose.yaml`. Fuera del Compose principal. Raft, Shamir 3 de 5, mount `transit`, clave `unijud-reservados` (`aes256-gcm96`, no exportable), AppRole, TLS, red interna sin puertos publicados |
| Observatorio | Sitio estático en `observatory/`. Arranque independiente |

## Componentes que se reutilizan

Se conectan al modelo nuevo. No se reescriben por existir.

- Sesión opaca, cookie `__Host-UNIJUD` (HttpOnly, Secure, SameSite=Strict), TOTP, CSRF, límite de intentos y prueba de posesión Ed25519. `shareds/security/SecurityConfiguration.java` y `DemoIdentity.java`. Spring asigna hoy `ROLE_CONSULTA` a todas las cuentas de demostración; el rol judicial sale de tablas. Ese catálogo no sobrevive al corte.
- Cliente Transit: `OpenBaoTransit`, `TransitEnvelope`, `TransitDocumentStore`, `SignedActivation`, `OracleActivationFence`, `TransitRewrap`.
- Patrón de bitácora append-only por privilegio (`AuditProvisioning`, `AuditTrail`). La tabla `evento_auditoria` queda como archivo histórico.
- Observatorio y evidencias de los gates históricos G1–G8. Esos identificadores no se renumeran a G01–G10.

## Esquema que queda como legado

No se amplía con columnas para imitar el modelo aprobado.

Flyway V1–V6, en `backend/src/main/resources/db/migration` y `db/migration-oracle`:

- `causa_publica`, `causa_restringida`, `causa_rit`
- `perfil_judicial`, `perfil_simulacion`, `perfil_auditor`, `dispositivo_auditoria_sintetico`
- `documento_reservado` (sobre local AES-256-GCM con DEK en AES-KW; ADR-004)

Bitácora, fuera de Flyway, en `db/audit/schema.sql` y `schema-oracle.sql`:

- `evento_auditoria`, `delegacion_causa`, `revocacion_delegacion`

Laboratorio Transit, en `sql/crypto-poc/`, owner `CRYPTO_OWNER`. No es el modelo judicial. Se conserva hasta que `DOCUMENTO_VERSION` absorba ese formato:

- `crypto_caso`, `crypto_documento`, `crypto_activacion`

Roles sembrados: `CONSULTA`, `LECTOR_RESERVADO`, `ADMIN_PERMISOS`, `SOPORTE` y presencia de `AUDITOR`. Cuentas sintéticas: `consulta-demo`, `lector-civil`, `lector-laboral`, `auditor-demo`, `soporte-demo`, `admin-demo`.

PDP actual: `ReservedCaseAuthorization`, política `UC-06-v1`, acciones `READ_RESTRICTED_CASE`, `VERIFY_RESTRICTED_DOCUMENT`, `READ_RESTRICTED_DOCUMENT` y `SIMULATE_EXCEPTIONAL_CONTENT`.

## Criptografía según evidencia ya escrita

`evidence/crypto/evidence-index.json` mantiene la decisión **NO-GO**. El aprovisionamiento `cryptopdb-provision-2026-12-15.json` terminó con salida 0, Flyway V1–V6, fence CLOSED y cero documentos Transit. `spring-agent-oracle-2026-12-15.json` (sin commit) declara salida 0 en TLS, sesión, escritura cerrada, fail-closed de auditoría y datakey por el bean inyectado, y a la vez deja escrito que no hubo manifiesto ni documento protegido persistido. CR-DR01 sigue **PARTIAL**. Shamir 3 de 5 está en `evidence/crypto/openbao/ceremonia-status.json`; la custodia física quedó simulada en una estación.

## Decisión de destino

El esquema V1–V6 es legado. El destino es el paquete de esta carpeta: ocho roles, 39 permisos, motor de políticas y el diccionario de 43 tablas de `docs/07-DATA-MODEL.md`, más las dos candidatas criptográficas cuando el corte las necesite como responsabilidad nueva. D71 y D95 siguen **PROPUESTA_PENDIENTE**.

`UNIJUD_APP` es la base central. El modelo nace vacío en ese usuario. Si la instancia actual no se puede vaciar, se crea un PDB nuevo con un `UNIJUD_APP` vacío. Esta inspección no ejecutó ese corte: no hay respaldo nuevo ni DDL aplicado. `AUDIT_OWNER` permanece separado.

La realineación de roles ya está decidida: Consultor no crea; el alta pasa a Ingresador y Tramitador; Juez no crea ni exporta; no hay rol Soporte. UC-04 se reescribe como acceso excepcional de un rol aprobado. Las pruebas actuales que dependen de `consulta-demo` creador, `lector-civil` creador o `soporte-demo` dejan de ser criterio de aceptación. Su evidencia histórica no se borra y tampoco se cita como vigencia del modelo nuevo.
