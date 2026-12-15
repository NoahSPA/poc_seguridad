# UNIJUD — Plan de ejecución de cifrado y resiliencia criptográfica

**Versión:** 1.0 · **Fecha:** 13 de diciembre de 2026  
**Estado:** propuesta de implementación; ninguna tarea se considera ejecutada.  
**Destinatarios:** agente de desarrollo (Codex), arquitectura, seguridad, infraestructura y DBA.  
**Hito de PoC:** 18 de diciembre de 2026, sujeto a disponibilidad del entorno y aprobaciones.

---

## 1. Objetivo y alcance

Implementar cifrado selectivo de contenido judicial reservado mediante **Envelope Encryption**, con Oracle 19c como almacenamiento, Spring Boot 4 como backend, Java JCA (AES-256-GCM) y OpenBao Transit como gestor de claves. Angular 22+ no administra claves ni ejecuta el cifrado de almacenamiento. Integrar con los controles de reserva y autorización existentes de UNIJUD.

El objetivo principal es demostrar confidencialidad, integridad criptográfica, recuperabilidad y capacidad de mantenimiento. El éxito no se mide por volumen de información, sino por evidencia reproducible de seguridad.

**Invariante principal:** no confirmar un documento cifrado con una versión KEK que no tenga una ruta de recuperación institucional verificada. Si no se puede garantizar la recuperabilidad de esa versión, se bloquean nuevas escrituras protegidas; nunca se almacena contenido sensible en claro como alternativa.

### 1.1 Alcance mínimo (PoC)

- Un caso vertical: escritura y lectura autorizada de un documento judicial sintético reservado, y rechazo de lecturas no autorizadas.
- Una instancia OpenBao con Raft persistente, TLS, autenticación de aplicación, políticas mínimas y auditoría.
- Una DEK aleatoria por versión de documento; KEK versionada de Transit por dominio de seguridad.
- Persistencia real en Oracle 19c, con DDL manual revisable y sin cambios destructivos en tablas existentes.
- Rotación y rewrap sin modificar el contenido cifrado; acceso a versiones históricas.
- Recuperación en infraestructura aislada a partir de respaldos de Oracle y OpenBao, con custodia independiente.
- Informe técnico y ejecutivo con resultados reales, métricas y brechas.

### 1.2 Fuera del alcance inicial

- Migración masiva de datos reales, procesamiento de PDFs de varios GB y optimización para alto volumen.
- Cifrado explícito de todas las columnas; búsquedas avanzadas sobre ciphertext; índices ciegos.
- HSM, Oracle TDE, clúster productivo multisitio, certificación FIPS y acreditación formal. Son líneas de evaluación posteriores, no requisitos para demostrar el mecanismo de aplicación.
- Cambios generales al build, a Maven o a componentes no relacionados con la prueba. Solo corregir bloqueos necesarios y registrar vulnerabilidades relevantes.

### 1.3 Supuestos y decisiones a validar

Se propone `unijud-lib-crypto` como librería transversal, un esquema/table dedicado de PoC y un límite inicial de 10 MiB por documento. No se ha inspeccionado el repositorio ni el esquema real. El agente debe adaptar nombres, convenciones, JDK, contratos de autorización y mecanismos de despliegue a lo existente. No asumir acceso administrativo a Oracle, licencias, repositorios o infraestructura de respaldo.

---

## 2. Arquitectura objetivo

```mermaid
flowchart TD
    A[Angular 22+] -->|HTTPS| G[Gateway existente]
    G --> S[Spring Boot 4 / servicio de negocio]
    S --> P[Política de autorización y reserva]
    P -->|Autorizado| C[unijud-lib-crypto / JCA AES-GCM]
    P -->|Denegado| X[Respuesta sin contenido]
    C -->|TLS / identidad de servicio| B[OpenBao Transit / KEK]
    C -->|Ciphertext + DEK envuelta + metadatos| O[(Oracle 19c)]
    B --> R[(Snapshot Raft)]
    O --> D[(Respaldo Oracle)]
    R --> W[Custodia externa e inmutable]
    D --> W
    K[Custodios Shamir 3 de 5] -.->|Desbloqueo autorizado| B
    M[Registro de versiones recuperables] --> C
    S --> AU[Auditoría y métricas]
    B --> AU
```

| Elemento | Función | Decisión |
|---|---|---|
| DEK | Cifra una versión de documento | AES-256, aleatoria, nueva por operación de cifrado |
| KEK | Envuelve las DEK | Transit `aes256-gcm96`, no exportable, versionada |
| Nonce | Parámetro de cifrado de contenido | 96 bits, generado mediante `SecureRandom`, nunca repetido bajo una misma DEK |
| Tag | Autenticidad/integridad | 128 bits, anexado al ciphertext |
| AAD | Vinculación a identidad inmutable | Formato canónico versionado; incluye dominio, documento y versión de contenido |
| Oracle | Persistencia transaccional | BLOB y metadatos, sin DEK en claro |
| OpenBao | Custodia y operaciones KEK | Raft persistente, TLS, políticas ACL separadas |
| Registro de activación | Control de versiones autorizadas | Identidad independiente, manifiesto firmado/verificado y persistente |

La aplicación descifra únicamente después de autorizar el acceso. El DBA sin acceso a la aplicación, al gestor ni a sus credenciales no puede recuperar el contenido por SQL. Un administrador capaz de comprometer simultáneamente la aplicación y el gestor sí puede representar una amenaza. El cifrado no reemplaza controles de acceso, TLS, integridad de las políticas de reserva ni auditoría.

### 2.1 Flujos principales

**Escritura:** autenticar → autorizar → validar tamaño y metadatos → comprobar versión KEK recuperable → obtener DEK y DEK envuelta → verificar versión de envoltura → cifrar con JCA → insertar contenido y metadatos atómicamente → confirmar → auditar. Si falla una etapa, no confirmar. Una reejecución del cifrado genera una DEK y nonce nuevos; usar idempotencia de negocio para evitar duplicados.

**Lectura:** autenticar → autorizar a nivel de objeto con fuente de políticas confiable → cargar registro → validar formato y alias de KEK contra lista permitida → desenvolver DEK → verificar tag GCM y AAD → entregar contenido autenticado → auditar. No devolver datos parciales antes de verificar el tag. La PoC limita el tamaño para mantener un tratamiento acotado en memoria. Revalidar autorización antes de entregar si el procesamiento es prolongado; no prometer retirar bytes ya entregados.

**Rotación:** preparar nueva versión KEK → respaldar → probar restauración y descifrado de canarios → aprobar versión → activar → generar nuevas DEK bajo esa versión → rewrap gradual de DEK históricas. No destruir las anteriores.

---

## 3. Modelo de amenazas y controles

| Amenaza | Control | Riesgo residual |
|---|---|---|
| Copia no autorizada de Oracle | Cifrado de aplicación | Metadatos no cifrados siguen visibles |
| DBA sin acceso a claves | Separación de identidades y redes | Modificar/borrar datos sigue siendo posible |
| Usuario con acceso a otra causa | Autorización de objeto previa al descifrado | Errores en política o fuente de autorización |
| Alteración de ciphertext, IV o AAD | GCM autenticado y validación | No evita eliminación ni rollback a una versión válida antigua |
| Sustitución o rollback de documentos | AAD con versión, controles de concurrencia y auditoría externa | Integridad histórica depende también de registros confiables |
| Pérdida del gestor | Snapshots, custodia y restauración ensayada | Pérdida de todas las copias y material de recuperación es irreversible |
| Borrado accidental de KEK | ACL, eliminación deshabilitada, respaldo inmutable | Administrador privilegiado requiere control compensatorio |
| Compromiso del backend | Identidad acotada, hardening, auditoría | El servicio autorizado puede acceder al contenido de su dominio |
| Caída del KMS | Timeouts, circuit breaker y fallo cerrado | Indisponibilidad temporal de documentos |
| Fugas en logs, cache o archivos temporales | Redacción, no cache de DEK, política de dumps y no-store | Memoria del proceso durante uso legítimo |

**Nota:** la separación frente al DBA requiere que el DBA no pueda alterar unilateralmente la fuente confiable de autorización o suplantar identidades del backend. Documentar cómo se logra, o declarar el riesgo residual.

---

## 4. Plan de ejecución (WBS)

Estados permitidos: `PENDING`, `IN_PROGRESS`, `BLOCKED`, `PASSED`, `FAILED`, `NOT_APPLICABLE`. Un estado `PASSED` exige evidencia reproducible. Todas las tareas comienzan en `PENDING`.

| ID | Actividad | Dependencia | Prioridad | Entregable / criterio de cierre |
|---|---|---|---|---|
| T01 | Inventariar repos, entorno y flujo de reserva | — | P0 | Inventario y ADR de alcance; identificar permisos Oracle y credenciales sin exponerlos |
| T02 | Definir contrato criptográfico y amenazas | T01 | P0 | ADR, formato v1, límites, estados y casos de uso |
| T03 | Desplegar OpenBao en entorno aislado | T01 | P0 | Compose, Raft persistente, TLS validado; reinicio conserva estado |
| T04 | Inicializar custodia y roles | T03 | P0 | 3 de 5, políticas, auditoría; sin root en app |
| T05 | Crear KEK y mecanismo de activación | T04 | P0 | Versión inicial recuperable, respaldo y manifiesto verificado |
| T06 | Crear DDL y repositorio Oracle | T02 | P0 | SQL revisable, aplicado manualmente en PoC; persistencia real |
| T07 | Implementar adaptador OpenBao | T04,T02 | P0 | Datakey, decrypt, rewrap; TLS, TTL, errores y timeouts |
| T08 | Implementar módulo JCA/Envelope | T07,T02 | P0 | Pruebas de vectores, round trip y alteración |
| T09 | Integrar flujo de reserva y persistencia | T05,T06,T08 | P0 | E2E lectura/escritura, autorización de objeto, fallo cerrado |
| T10 | Automatizar respaldos y manifiestos | T05,T06 | P0 | Snapshots, backup Oracle, inventario de custodia, alertas |
| T11 | Implementar rotación y rewrap seguro | T09,T10 | P0 | v1→v2, aprobación, idempotencia, conservación de histórico |
| T12 | Ensayar recuperación en entorno limpio | T10,T11 | P0 | Oracle y OpenBao restaurados; canarios y corpus completo verificados |
| T13 | Pruebas negativas y análisis de seguridad | T09,T11 | P0 | Suite E2E, revisión de ACL, escaneo de secretos y dependencias |
| T14 | Medir latencia y disponibilidad | T09,T12 | P1 | p50/p95/p99, tiempos de recuperación y muestra reportada |
| T15 | Informe, demo y cierre de gates | T12,T13,T14 | P0 | Dashboard de evidencia, riesgos, decisión Go/No-Go |

### 4.1 Agenda propuesta para el hito de la PoC

| Día | Objetivo | Salida requerida |
|---|---|---|
| Lun 14/12 | Alcance, infraestructura y custodios | T01–T05; primera recuperación de canario KEK |
| Mar 15/12 | Implementación en paralelo | T06–T08 y base de T10 |
| Mié 16/12 | Vertical slice funcional y rotación | T09–T11; pruebas negativas iniciales |
| Jue 17/12 | Recuperación y verificación | T12–T14, correcciones críticas |
| Vie 18/12 | Cierre, evidencias y demostración | T15; declarar lo no aprobado |

Es una secuencia objetivo, no compromiso de plazo. Si falta Oracle, custodia o almacenamiento externo, continuar pruebas unitarias con datos sintéticos, marcar el gate afectado como `BLOCKED` y no sustituir evidencia real por mocks.

### 4.2 Paralelización sugerida para agentes

- Agente A (infra): T03–T05 y T10. No obtiene secretos reales de custodios ni los almacena.
- Agente B (backend): T02, T07–T08; publica contrato común antes de integrar.
- Agente C (Oracle/negocio): T06, T09; scripts SQL para aplicación manual.
- Agente D (QA/seguridad): T12–T14, pruebas de ACL y fallos; independiente de quien implementa.
- Agente coordinador: T01, T11, T15; resuelve contratos, consolida evidencias y actualiza gates.

Evitar modificaciones simultáneas sobre los mismos archivos. Trabajar con ramas/worktrees o división explícita de propiedad. Integrar cambios pequeños y revisar antes de combinar.

---

## 5. Infraestructura y configuración de OpenBao (T03–T05)

### 5.1 Despliegue reproducible

- Imagen OpenBao de versión estable fijada por tag y digest; registrar versión, licencia, SBOM y análisis de vulnerabilidades. No usar `latest` ni modo `dev`.
- Docker Compose de PoC con usuario no root cuando sea compatible, volumen Raft persistente, almacenamiento de auditoría independiente, healthcheck consciente de estado sealed/uninitialized, red privada y límites de recursos.
- TLS con CA confiable, validación de nombre del servidor, sin `tls_skip_verify`. No exponer el API a Internet. No montar Docker socket en el gestor.
- Configurar `storage "raft"`, `api_addr`, `cluster_addr`, identificadores de nodos, rutas de certificados y política de permisos de archivos. Documentar capacidades/IPC-lock y requisitos de memoria según la versión elegida; evitar deshabilitarlos sin justificación.
- Configurar `BAO_ADDR` y CA mediante configuración no secreta. Credenciales de bootstrap por mecanismo protegido, no por repositorio ni variables visibles en Compose versionado.
- Probar `bao status`, reinicio, sellado/desellado, autenticación y persistencia. Distinguir healthcheck de readiness para operaciones criptográficas.

### 5.2 Ceremonia inicial de custodia

Inicializar con Shamir 5 participaciones y umbral 3; preferir participaciones cifradas a las claves públicas individuales de los custodios con las opciones compatibles del CLI. Las participaciones son material de desbloqueo de OpenBao, no fragmentos de cada KEK de Transit.

- Cinco custodios institucionales identificados, con sustitutos y custodia separada de sus participaciones. Para PoC, simulación explícita de roles; para producción, personas y almacenamiento independientes.
- Las participaciones nunca se incluyen en Git, tickets, consola registrada, archivos de evidencias, logs de CI ni conversaciones con agentes IA.
- La inicialización y recuperación requieren intervención humana autorizada. El agente puede preparar scripts y runbooks, pero no guardar ni solicitar las claves reales.
- Utilizar root solo para bootstrap o emergencia aprobada; revocarlo al finalizar. Registrar procedimiento de generación de root de emergencia sin depender de conservar indefinidamente el token inicial.
- Registrar generación de sellado, responsables, ubicación lógica de material y prueba de acceso sin revelar valores. Mantener material correspondiente a snapshots históricos tras rekey hasta su expiración aprobada.

### 5.3 Políticas mínimas

Separar identidad de ejecución, mantenimiento de claves, backup, restauración y auditoría. Para la aplicación, usar identidad de workload si está disponible o AppRole con SecretID de vida corta, entrega protegida (response wrapping) y tokens renovables o reautenticación controlada. Prohibir root y tokens de larga vida en la aplicación.

Ejemplo HCL conceptual para una KEK del dominio de documentos reservados (validar paths exactos según mount y versión fijados):

```hcl
path "transit/datakey/plaintext/unijud-reservados" {
  capabilities = ["update"]
}
path "transit/decrypt/unijud-reservados" {
  capabilities = ["update"]
}
```

Identidad de rewrap: solo `update` en `transit/rewrap/unijud-reservados`. Identidad de rotación: permisos mínimos para leer configuración/metadatos y rotar la KEK específica; no descifrar. Identidad de backup: permisos limitados para snapshot; aislar restauración, que puede sobrescribir estado. Mantener `deletion_allowed=false`, `exportable=false`, `allow_plaintext_backup=false`; desactivar rotación automática hasta implementar el flujo de activación. No elevar `min_decryption_version` ni recortar histórico durante la PoC.

La política de versión aprobada debe aplicarse también en la integración: las ACL por path no bastan para garantizar que no se use una versión nueva por defecto. Evaluar restricciones ACL de parámetros si la versión fijada las admite; validar en pruebas reales.

### 5.4 Auditoría

Habilitar al menos un dispositivo de auditoría en PoC y diseñar dos destinos independientes para producción. No activar `log_raw`; comprobar que DEK, tokens y contenido no quedan expuestos. Correlacionar auditoría de negocio y del gestor sin registrar secretos. Probar falta de espacio/fallo del destino y comportamiento según configuración.

---

## 6. Contrato criptográfico e integración Java (T02, T07–T09)

### 6.1 Contrato v1

- Transformación JCA: `AES/GCM/NoPadding`; clave 256 bits, nonce de 12 bytes, tag de 16 bytes (`GCMParameterSpec(128, iv)`).
- Una DEK por versión inmutable de contenido; no reutilizarla para editar documentos. El rewrap no cambia la DEK, el nonce ni el ciphertext.
- AAD v1: serialización UTF-8 inequívoca, por ejemplo campos de longitud prefijada y orden fijo: versión de formato, dominio, identificador de documento, versión de contenido. No incluir versión KEK ni la DEK envuelta porque cambian al hacer rewrap. No incluir campos mutables salvo que se diseñe recifrado.
- Validar longitudes, algoritmo, formato y tamaños antes de descifrar. Rechazar versiones desconocidas; sin fallback a texto claro ni otros algoritmos.
- Evitar `String` para DEK en claro cuando sea viable; minimizar copias y limpiar arreglos de bytes en `finally`. Java no garantiza borrado físico completo de memoria. No habilitar volcados automáticos de heap sin controles, ni capturar cuerpos HTTP del KMS.
- No almacenar DEK en caché en PoC. Para contenido de mayor tamaño, diseñar posteriormente un formato autenticado por segmentos con revisión especializada; no exponer plaintext antes de autenticación.

### 6.2 Interfaces propuestas

```text
EncryptionService.encrypt(plaintext, documentContext) -> EncryptedPayload
EncryptionService.decrypt(payload, documentContext) -> bytes
KeyManagementService.generateDataKey(keyAlias, approvedVersion) -> DataKey
KeyManagementService.unwrap(keyAlias, wrappedDek) -> secret bytes
KeyManagementService.rewrap(keyAlias, wrappedDek, approvedVersion) -> wrappedDek
KeyActivationRegistry.requireRecoverableVersion(keyAlias) -> approvedVersion
```

Separar API, implementación JCA, adaptador OpenBao y auto-configuración. El servicio de negocio es responsable de autenticar y autorizar, no la librería criptográfica aislada. No exponer un endpoint genérico que permita descifrar cualquier ciphertext suministrado por un usuario.

### 6.3 API Transit

| Operación | Endpoint (relativo a `/v1/`) | Parámetros relevantes |
|---|---|---|
| Crear clave | `transit/keys/{alias}` | tipo, exportación deshabilitada |
| Generar DEK | `transit/datakey/plaintext/{alias}` | `bits=256`, `key_version` explícita si la versión fijada lo soporta |
| Desenvolver DEK | `transit/decrypt/{alias}` | ciphertext de la DEK |
| Rotar | `transit/keys/{alias}/rotate` | control administrativo |
| Rewrap | `transit/rewrap/{alias}` | ciphertext y versión destino aprobada |

Confirmar esquema exacto en la documentación versionada y con prueba de integración. El adaptador debe comprobar que la respuesta de datakey/rewrap lleva la versión autorizada; no aceptar silenciosamente una versión diferente. Si la API fijada no permite generar DEK bajo una versión explícita, usar pausa de escrituras durante rotación y comprobar que `latest_version` es la aprobada antes y después; si no puede garantizarse ausencia de carrera, bloquear la activación y rediseñar. No confiar únicamente en `latest`.

Definir timeouts de conexión/lectura, circuit breaker, límites de concurrencia y errores tipados. No efectuar reintentos infinitos. Una operación de generación que expire puede descartarse; el reintento genera una nueva DEK. No realizar llamadas de red innecesarias dentro de transacciones Oracle largas.

### 6.4 API de negocio y comportamiento de fallos

| Caso | Resultado |
|---|---|
| Usuario autorizado y documento válido | Contenido autenticado |
| Falta de autorización | 403 o 404 según contrato anti-enumeración existente |
| Token inválido | 401 |
| KMS caído/sellado, no hay versión recuperable | 503 genérico y alerta interna |
| Tag incorrecto / metadatos inválidos | No entregar contenido; error genérico 500 y alerta de integridad |
| Tamaño excedido | 413 antes de procesar contenido |

No exponer rutas internas, claves ni detalles criptográficos en mensajes. Cabeceras `Cache-Control: no-store` para respuestas sensibles y excluir cuerpos del tracing. El frontend solo consume el contrato de negocio.

---

## 7. Persistencia Oracle (T06)

Crear un script DDL separado y revisable. Este ejemplo es orientativo para el esquema aislado de PoC; no sustituye convenciones reales de UNIJUD. La creación y grants se realizan manualmente por el DBA autorizado, nunca por la cuenta runtime de la aplicación.

```sql
CREATE TABLE TO_POC_DOCUMENTO_CRIPTO (
    UID_DOCUMENTO        VARCHAR2(36 CHAR) NOT NULL,
    NUM_VERSION          NUMBER(10,0) NOT NULL,
    COD_DOMINIO          VARCHAR2(50 CHAR) NOT NULL,
    BLB_CIFRADO          BLOB NOT NULL,
    DEK_CIFRADA          VARCHAR2(4000 BYTE) NOT NULL,
    KEK_ALIAS            VARCHAR2(150 CHAR) NOT NULL,
    KEK_VERSION          NUMBER(10,0) NOT NULL,
    IV_CIFRADO           RAW(12) NOT NULL,
    ALGORITMO            VARCHAR2(30 CHAR) DEFAULT 'AES-256-GCM' NOT NULL,
    VERSION_FORMATO      NUMBER(5,0) DEFAULT 1 NOT NULL,
    FEC_CIFRADO          TIMESTAMP WITH TIME ZONE DEFAULT SYSTIMESTAMP NOT NULL,
    NUM_REVISION         NUMBER(12,0) DEFAULT 0 NOT NULL,
    CONSTRAINT PK_POC_DOC_CRIPTO PRIMARY KEY (UID_DOCUMENTO, NUM_VERSION),
    CONSTRAINT CK_POC_DOC_VERSION CHECK (NUM_VERSION > 0 AND KEK_VERSION > 0),
    CONSTRAINT CK_POC_DOC_ALG CHECK (ALGORITMO = 'AES-256-GCM'),
    CONSTRAINT CK_POC_DOC_FORMATO CHECK (VERSION_FORMATO = 1)
);
CREATE INDEX IX_POC_DOC_KEK
    ON TO_POC_DOCUMENTO_CRIPTO (KEK_ALIAS, KEK_VERSION);
```

- El BLOB incluye tag de 16 bytes al final. El backend valida longitud exacta de IV (RAW(12) solo fija máximo), tamaño mínimo de ciphertext y coherencia entre versión de envoltura y columna KEK_VERSION.
- Validar tamaño de DEK envuelta con API real antes de congelar el DDL. No persistir plaintext ni claves sin envolver, tampoco en tablas intermedias, colas, temporales o trazas.
- Persistir contenido y metadatos en una sola transacción, junto a estado de negocio cuando corresponda. No introducir commits en procedimientos internos que rompan atomicidad.
- Usar `NUM_REVISION` para compare-and-set en rewrap; una actualización concurrente no debe sobrescribir un cambio de otra ejecución.
- Entregar scripts `01-create.sql`, `02-grants.sql`, `03-verify.sql` y rollback documentado. DDL Oracle realiza commits implícitos: no asumir rollback transaccional de creación. Cualquier limpieza se limita al esquema aislado autorizado, después de respaldo y revisión humana.
- No crear triggers de cifrado ni modificar tablas de negocio existentes sin ADR. Para producción, diseñar migración aditiva, validación de inventario, lectura controlada y remediación de copias antiguas en claro.

---

## 8. Respaldo, activación y recuperación de claves (T05, T10)

### 8.1 Qué se respalda

| Artefacto | Frecuencia inicial propuesta | Custodia |
|---|---|---|
| Snapshot Raft | Antes/después de cambios críticos y diario | Repositorio externo, cifrado, inmutable |
| Oracle | RMAN según política y logs para PITR cuando aplique | Almacenamiento independiente del volumen de datos |
| Material Shamir | En inicialización/rekey y validación periódica | Custodios separados, nunca junto al snapshot |
| Configuración/ACL/IaC | Cada cambio aprobado | Git sin secretos + copia externa |
| Manifiestos de recuperación | Cada versión y conjunto de respaldo | Registro firmado con copia independiente |
| CA/certificados, credenciales de restauración | Según ciclo de vida | Custodia independiente, procedimiento de renovación |
| Wallet TDE (si se habilita) | Cada cambio de clave | Separado de backups Oracle; histórico retenido |

Aplicar 3-2-1 con al menos una copia offline o inmutable y otra ubicación. Cifrado adicional de backup solo con claves cuya recuperación sea independiente del OpenBao que se intenta restaurar; evitar dependencia circular. La política de retención se acuerda con continuidad operacional y obligaciones de conservación judicial. No definir destrucción automática de históricos.

### 8.2 Gate de activación de KEK

Estados de cada versión: `CREATED → BACKED_UP → RESTORE_VERIFIED → APPROVED → ACTIVE → RETIRED`. Una versión retirada sigue disponible para descifrar históricos.

1. Cerrar escrituras protegidas mediante el control transaccional de Oracle antes de rotar. La versión anterior sigue accesible para lectura de históricos autorizados.
2. Crear/rotar KEK mediante identidad de mantenimiento con exclusión mutua; generar un canario sintético bajo la versión nueva.
3. Capturar snapshot Raft con esa versión. Guardar dos copias independientes, obtener confirmación durable, comprobar checksum y registrar retención e identificadores.
4. Restaurar snapshot en instancia desechable aislada; usar material de sellado correcto y verificar el descifrado del canario. Proteger el contenido de los snapshots: incluyen estado de seguridad y material criptográfico cifrado.
5. Confirmar la recuperación Oracle al SCN objetivo y vincular su evidencia, el snapshot Raft y el canario al bundle firmado v2. Registrar la aprobación y la secuencia en la custodia independiente.
6. Publicar el bundle y habilitar en Oracle la secuencia, el hash del manifiesto, la versión KEK y el vencimiento exactos con la identidad de operación autorizada. Cerrar escrituras si la aprobación deja de cumplir el gate.
7. Probar escritura y lectura de un documento bajo la nueva versión; mantener históricos.

La firma del manifiesto requiere una raíz de confianza independiente del gestor perdido. En PoC puede utilizarse una clave de firma de laboratorio bajo custodia separada; no afirmar control institucional completo hasta que se valide operativamente. El manifiesto no es un respaldo: demuestra la relación con respaldos y pruebas.

**Concurrencia:** evitar que una rotación automática, otra instancia o una configuración desactualizada active una versión no aprobada. Ejecutar prueba E2E de escritura concurrente durante rotación. El circuito debe rechazar antes del commit cualquier DEK con versión inesperada. Nunca restaurar un snapshot antiguo sobre el gestor activo para deshacer una rotación.

### 8.3 Manifiesto de recuperación

El [contrato de activación criptográfica v2](../security/crypto/CONTRATO-ACTIVACION.md) describe el esquema, la raíz de confianza, el vínculo con Oracle y los procedimientos de emisión y revocación.

---

## 9. Rotación y rewrap (T11)

- Rotar KEK en una operación administrativa explícita, no por solicitud de usuario. Aplicar primero el gate de recuperación de la sección 8.
- La aplicación empieza a usar la versión nueva aprobada. Mantener las antiguas para descifrado y respaldos históricos.
- Job de rewrap independiente: consulta por alias/versión, lotes pequeños, checkpoints y compare-and-set sobre revisión. No necesita permiso de decrypt ni recibe la DEK en claro.
- Por registro, validar versión destino aprobada, actualizar únicamente DEK envuelta, versión KEK y revisión en una transacción. Si se interrumpe, reanudar de forma idempotente.
- Verificar que hash de ciphertext/IV no cambió y que el contenido puede descifrarse. El hash de contenido en claro se usa solo para fixtures sintéticos de prueba, no como nuevo índice de datos sensibles.
- Tras rewrap, no borrar versiones antiguas: Oracle PITR, copias RMAN, exportaciones, archivos retenidos y snapshots anteriores pueden referenciarlas.

**Compromiso de clave:** rewrap por sí solo no remedia una exposición de KEK y copias previas de DEK envueltas. Si se confirma compromiso, detener uso, revocar credenciales, preservar evidencia y evaluar recifrado con nuevas DEK y KEK independiente. No prometer recuperar confidencialidad de copias ya filtradas.

---

## 10. Runbook de recuperación integral (T12)

### 10.1 Preparación

Usar únicamente datos sintéticos en entorno dedicado, con nombres/volúmenes identificados inequívocamente y sin conectividad con producción. No borrar ni modificar el entorno fuente; simular pérdida levantando un destino nuevo sin acceso a volúmenes originales. Operaciones destructivas, si se autorizan para una demo, requieren revisión humana y prueba previa de respaldo.

1. Generar corpus de prueba con documentos de diferentes tamaños y versiones KEK v1 y v2, incluyendo registros rewrapped y no rewrapped. Guardar hashes de fixtures, IDs y conteos esperados.
2. Obtener backup Oracle con SCN/fecha objetivo, logs necesarios y credenciales de recuperación. Inventariar alias/versiones que requiere ese punto. Seleccionar snapshot OpenBao que cubra **todas** esas versiones y su material de sellado asociado; no basta que ambos respaldos sean del mismo día.
3. Verificar firmas, checksums, retención, permisos y disponibilidad de las copias externas. Medir hora de inicio.
4. Levantar OpenBao limpio con versión/configuración compatible, CA y red aisladas. Para restauración normal, seguir procedimiento documentado para material de sellado coincidente. Si el destino fue inicializado de nuevo, puede requerirse `snapshot-force` (CLI `-force` según versión), que omite la comprobación de correspondencia de sellado; no recupera claves perdidas ni sustituye las participaciones originales.
5. En restauración a destino nuevo, preparar acceso administrativo temporal de bootstrap, ejecutar restauración aprobada, aplicar el material de desbloqueo correspondiente al snapshot original, recuperar acceso administrativo mediante procedimiento oficial si corresponde, y verificar estado operativo. Revocar credenciales temporales. Las políticas/tokens del snapshot son históricos: reconciliar revocaciones y emitir identidades nuevas antes de conectar la aplicación.
6. Restaurar Oracle en instancia aislada (RMAN para gate integral). Si el entorno solo permite export/import de un esquema, ejecutar esa prueba parcial y registrar que el gate RMAN queda pendiente; no equivalen a recuperación integral.
7. Verificar consistencia de metadatos, registro de versiones recuperables y políticas de reserva. Mantener tráfico de escritura deshabilitado hasta confirmar que no hay claves faltantes.
8. Reconfigurar backend con nuevas credenciales y destino restaurado. Validar corpus completo, hashes, versiones antiguas, autorización negativa y manipulación de contenido. Medir fin de RTO al momento de recuperar servicio de forma segura, no al iniciar el contenedor.
9. Guardar evidencia redactada de restauración, resultados, responsables, tiempos y brechas. Limpiar entorno según autorización y conservar artefactos no sensibles.

Comandos orientativos de operador (validar contra versión fijada; ejecutar únicamente en entorno autorizado):

```bash
bao status
bao operator raft snapshot save <ruta-protegida>/backup.snap
# Restauración estándar en destino de recuperación autorizado:
bao operator raft snapshot restore <ruta-protegida>/backup.snap
```

El procedimiento de restauración forzada debe permanecer en un runbook de emergencia con doble autorización. Nunca usarlo rutinariamente ni sobre producción en servicio. Documentar la secuencia de inicialización y desellado validada en la versión elegida, no asumir que el comando anterior basta para un clúster nuevo.

### 10.2 Fallos a simular

| Fallo | Respuesta exigida |
|---|---|
| OpenBao no disponible | Lecturas y escrituras protegidas fallan cerrado; alerta y recuperación |
| Pérdida del volumen original | Restaurar con snapshot externo y custodia |
| Snapshot reciente corrupto | Seleccionar copia válida que cubra versiones requeridas |
| Snapshot anterior a v2 | Detectar faltante y bloquear servicio; seleccionar copia compatible |
| Dos custodios indisponibles | Tres participaciones restantes permiten recuperar el entorno de laboratorio |
| Solo dos participaciones | No se desbloquea; no buscar bypass |
| Material de generación de sellado incorrecta | Restauración no utilizable; recuperar material correcto |
| Oracle y OpenBao perdidos | Recuperación conjunta sin volúmenes originales |

No existe garantía absoluta de recuperación si se pierden simultáneamente todas las copias de claves y el material necesario para abrirlas. La arquitectura reduce ese riesgo, no lo elimina.

---

## 11. Matriz de pruebas y gates (T12–T14)

| ID | Tipo | Caso | Resultado / evidencia |
|---|---|---|---|
| E01 | Unit | AES-GCM round trip, vectores conocidos | Bytes iguales y tag correcto |
| E02 | Unit | Misma entrada cifrada dos veces | DEK/nonce nuevos, ciphertext distinto |
| E03 | Unit | Alterar ciphertext/tag/nonce/AAD | Rechazo sin entregar bytes |
| E04 | Unit | Formato desconocido/tamaño inválido | Rechazo antes de procesamiento |
| E05 | Integration | Transit real: generar y desenvolver DEK | Clave de 32 bytes y versión esperada |
| E06 | Integration | ACL de app contra rotar/borrar/exportar | Operaciones administrativas denegadas |
| E07 | Integration | Identidad rewrap intenta decrypt | Denegado |
| E08 | Integration | Oracle: commit y rollback ante fallo | No hay filas parciales ni contenido claro |
| E09 | E2E | DBA de laboratorio sin credenciales KMS consulta BLOB | No recupera fixture en claro por SQL |
| E10 | E2E | Lectura autorizada | Documento coincide byte a byte |
| E11 | E2E | Sin permiso / otra causa / otra competencia | Denegación y cero llamadas decrypt para esa solicitud |
| E12 | E2E | Revocar permiso y realizar nueva lectura | Denegado conforme a política; medir propagación |
| E13 | E2E | Intercambiar ciphertext/DEK entre documentos | Fallo de autenticación |
| E14 | E2E | KMS sellado, offline o timeout | Sin plaintext ni commits protegidos; respuesta genérica |
| E15 | E2E | Versión nueva sin respaldo aprobado | No se confirma registro con versión no aprobada |
| E16 | E2E | Rotación concurrente con escrituras | Solo versiones autorizadas en filas confirmadas |
| E17 | E2E | Rotar y rewrap con interrupción/reintento | Ciphertext e IV invariantes; recuperación correcta |
| E18 | E2E | Restaurar snapshot v1 cuando Oracle requiere v2 | Gate bloquea; alerta por versión ausente |
| E19 | DR | Recuperar OpenBao en volumen limpio | Descifrado de todos los canarios históricos |
| E20 | DR | Recuperar Oracle y OpenBao en infraestructura nueva | 100% corpus recuperado, SCN/RPO/RTO registrados |
| E21 | DR | Shamir 3 de 5 / umbral insuficiente | 3 desbloquean; 2 no; sin secretos en evidencia |
| E22 | Security | Buscar contenido fixture y tokens en logs/traces | Sin coincidencias sensibles; revisar excepciones |
| E23 | Security | TLS con CA no confiable/nombre inválido | Conexión rechazada |
| E24 | Security | Restauración de políticas y credenciales antiguas | Reconciliación y revocación antes de habilitar tráfico |
| E25 | Performance | Baseline vs cifrado, lectura/escritura | p50/p95/p99, CPU, tamaño, muestra y errores |
| E26 | Security | Manipulación de manifiesto de activación | Firma/validación fallida, nuevas escrituras bloqueadas |
| E27 | E2E | Fallo de transacción o reintento de petición | Sin duplicados de negocio ni reutilización de nonce/DEK |
| E28 | DR | Copia corrupta y uso de copia secundaria | Integridad verificada, restauración exitosa |

Usar JUnit 5 y herramientas de integración compatibles con el repositorio; Testcontainers donde la infraestructura lo permita. Las pruebas con mocks son útiles para ramas de error, pero E05–E28 requieren las dependencias reales pertinentes para declarar evidencia de integración/E2E. Registrar resultados por ID, no marcar como exitoso un caso omitido.

### Gates de aceptación

| Gate | Criterio bloqueante | Evidencia |
|---|---|---|
| G1 — Criptografía | E01–E05 aprobados | Reportes de pruebas, contrato v1 |
| G2 — Autorización y aislamiento | E06–E14, E23 aprobados | ACL, E2E, auditoría correlacionada |
| G3 — Recuperabilidad de nuevas claves | E15–E18, E26–E27 aprobados | Manifiestos, prueba de carrera, inventario de versiones |
| G4 — Continuidad | E19–E21, E24, E28 aprobados | Restauración real y evidencia de corpus |
| G5 — Operabilidad | E22, E25 y revisión de seguridad | Métricas, escaneos y riesgos; sin hallazgos críticos no aceptados |

Si existe un sistema de gates previo en UNIJUD, usar prefijo `CRYPTO-G1` a `CRYPTO-G5` para no reemplazar ni confundir los existentes. La PoC no acredita cumplimiento normativo ni certificación por el solo hecho de aprobar estos gates.

---

## 12. Métricas, observabilidad y madurez

| Indicador | Objetivo propuesto | Método |
|---|---|---|
| Documentos recuperados | 100% del corpus | IDs/conteo/hash de fixtures |
| Versiones usadas sin respaldo verificado | 0 | Inventario Oracle vs registro aprobado |
| RPO de material KEK activado | 0 como objetivo, no garantía absoluta | Comprobar que toda versión utilizada tiene copia recuperable independiente |
| RPO Oracle | Medido; objetivo institucional por acordar | SCN/fecha recuperada frente a punto requerido |
| RTO OpenBao | Objetivo PoC ≤60 min | Cronómetro desde incidente hasta operación segura |
| RTO integral | Medido, objetivo por acordar | Desde incidente hasta restaurar acceso de negocio |
| Accesos sin autorización | 0 exitosos en suite | E2E y logs correlacionados |
| Secretos en logs | 0 hallazgos en corpus inspeccionado | Escaneo/redacción |
| Latencia de operaciones | Medir baseline y p50/p95/p99 | Escenarios de 1 KiB, 100 KiB, 1 MiB y 10 MiB; declarar muestras y concurrencia |
| Backup restaurado con éxito | 100% de los conjuntos ensayados | Acta de restauración y cobertura |

Instrumentar Micrometer/Prometheus según stack existente: latencia `generate/unwrap/rewrap`, errores KMS, estado sealed, antigüedad del último backup, versión sin respaldo, fallos GCM y backlog de rewrap. No usar identificadores de causas/personas como labels ni registrar contenido o DEK. Correlacionar con request ID opaco. Alertar sobre fallos de backup, auditoría, activación y discrepancias de versión.

### Escala de madurez por dimensión

0 = no implementado; 1 = documentado; 2 = implementado y prueba básica; 3 = pruebas E2E negativas y repetibles; 4 = operación y recuperación ensayadas con evidencia; 5 = gestión continua, revisión independiente y controles institucionales demostrados.

Evaluar por separado criptografía, autorización, custodia, recuperación, rotación, observabilidad, seguridad del despliegue y mantenibilidad. El nivel de cada dimensión se determina por evidencia, no por autodeclaración. Si un gate P0 falla, no ocultarlo mediante un promedio. Estado inicial: **no evaluado**.

---

## 13. Entregables esperados y estructura de repositorio

```text
unijud-lib-crypto/                # API, core JCA, adaptador OpenBao, pruebas
infra/crypto-poc/
  compose.yaml
  config/                         # sin secretos
  policies/
  scripts/                        # bootstrap, backup, verificación; no incluir claves
  README.md
sql/crypto-poc/
  01-create.sql
  02-grants.sql
  03-verify.sql
  04-rollback-reviewed.sql
docs/crypto/                     # adaptar al repositorio real
  ADR-crypto.md
  threat-model.md
  key-management-policy.md
  runbook-backup-restore.md
  runbook-key-rotation.md
  runbook-key-compromise.md
  test-matrix.md
  production-readiness.md
  evidence-index.json
  report/                         # informe Markdown/HTML interactivo
```

Todos los directorios son propuestas. Ajustar al layout real antes de generar archivos. Guardar solo evidencias redactadas bajo `evidence/`, con ID de ejecución, fecha, commit, versiones, entorno, resultado, duración y referencia al reporte. Los snapshots, wallets, participaciones, certificados privados y secretos quedan fuera del repositorio y de los entregables.

### Informe interactivo

Generar HTML autocontenido o reutilizar dashboard existente, alimentado por JSON de resultados reales. Mostrar arquitectura, flujo de reserva, estado WBS, resultados por ID, gates, cobertura de versiones KEK, métricas, línea de tiempo de recuperación, riesgos residuales y decisión Go/No-Go. No generar gráficos con cifras ficticias: mostrar `N/D` o `PENDING` cuando no haya mediciones. No incluir contenido judicial, datos personales ni material criptográfico.

---

## 14. Preparación para producción (no confundir con la PoC)

- Clúster Raft de 3 nodos distribuidos entre dominios de fallo; tolera pérdida de un nodo si se mantiene quorum. Evaluar 5 nodos o recuperación multisitio según SLA. Replicación no equivale a backup.
- Custodia institucional real con separación de funciones, control dual, sustitución y revisión de accesos; procedimiento de emergencia y simulacros trimestrales iniciales.
- Backups externos inmutables con retención legal, monitoreo de integridad y pruebas periódicas; capacidad de recuperación aun cuando los administradores originales no estén disponibles.
- Identidad de workloads, TLS/mTLS según modelo, hardening, actualizaciones, SBOM, análisis de vulnerabilidades y registros protegidos.
- Revisión del tamaño de documentos, latencia, concurrencia, HA y comportamiento ante degradación de red; redimensionar desde pruebas.
- Evaluar Oracle TDE como capa adicional, validar licenciamiento y estrategia independiente de recuperación de wallet; evaluar HSM y requisitos de módulos criptográficos certificados según política institucional.
- Definir política de conservación y destrucción de claves con área jurídica/archivo; no eliminar históricos mientras datos retenidos los requieran.
- Para migración de información existente: inventario de copias en claro, migración aditiva y por lotes, verificación, plan de reversión autorizado y retiro seguro de copias antiguas según obligaciones de conservación.

---

## 15. Instrucciones de ejecución para el agente IA

1. Leer este documento completo y las convenciones del repositorio. Inventariar antes de cambiar archivos. Crear `execution-status.md` y `evidence-index.json` con todas las tareas en `PENDING`.
2. Identificar qué componentes ya existen y reutilizarlos; no introducir un segundo gateway, mecanismo de autorización o gestor si uno institucional satisface los controles y se aprueba su uso. Registrar toda desviación en un ADR.
3. Ejecutar las tareas por dependencias y en paralelo cuando no compartan archivos. Generar primero contratos, políticas y pruebas. Los cambios de Oracle se entregan como scripts para aplicación manual; no aplicar DDL en entornos compartidos.
4. Limitar todas las pruebas a entorno sintético explícitamente autorizado. No borrar volúmenes existentes ni ejecutar restauraciones sobre servicios activos. No incorporar datos reales ni credenciales de producción.
5. Para decisiones de custodia, firma, accesos, restauración administrativa y cambios de política, dejar pasos manuales con responsable, precondiciones y evidencia sin secretos. No inventar aprobaciones.
6. Validar documentación de la versión exacta de OpenBao elegida (especialmente datakey `key_version`, restore y ACL); fijar dependencias. Si la versión no satisface el contrato, registrar `BLOCKED` y proponer alternativa sin degradar controles.
7. Ejecutar pruebas reales y registrar comando reproducible, código de salida, fecha, versión y evidencia redactada. Si no es posible ejecutar, declarar por qué. No usar mocks para declarar recuperación real ni reportar resultados estimados como observados.
8. Priorizar los gates criptográficos. No ampliar trabajo a mejoras generales de Maven u otras dependencias sin relación con el objetivo. Escalar vulnerabilidades que sí afecten el riesgo del producto.
9. Tras cada tarea, actualizar estados y riesgos. Entregar commits acotados, scripts, pruebas, runbooks, reporte de evidencia y decisiones de arquitectura.
10. Cerrar solo cuando todos los gates P0 hayan sido demostrados. Si no, entregar implementación parcial y decisión `NO-GO` explícita para el alcance no verificado.

### Definition of Done

- [ ] Existe vertical slice de documento protegido con autorización real.
- [ ] SQL directo no revela plaintext al rol DBA de prueba sin acceso criptográfico.
- [ ] El contenido alterado no se entrega.
- [ ] Ninguna versión de KEK sin respaldo aprobado puede proteger un registro confirmado.
- [ ] Rotación y rewrap funcionan con históricos y reintentos.
- [ ] Oracle y OpenBao son recuperables conjuntamente desde copias independientes; si RMAN no se ejecuta, G4 permanece pendiente.
- [ ] Las pruebas de custodia y snapshots históricos demuestran recuperabilidad dentro del alcance.
- [ ] No hay secretos ni datos reales en código, logs, scripts ni evidencias.
- [ ] Informe ejecutivo refleja brechas y métricas observadas, sin resultados inventados.
- [ ] Existe runbook operativo y revisión humana de riesgos pendientes.

---

## 16. Fuentes oficiales y referencias técnicas

Consultar la edición exacta de la tecnología fijada al implementar. Las referencias se verificaron para preparar el plan el 13/12/2026; las páginas `next` son referencias de API en evolución y no deben sustituir la documentación de la versión estable elegida.

- OpenBao: [Documentación](https://openbao.org/docs/), [Transit engine](https://openbao.org/docs/next/secrets/transit/), [Transit API](https://openbao.org/docs/next/api/secret/transit/).
- OpenBao: [Raft storage](https://openbao.org/docs/configuration/storage/raft/), [Raft CLI](https://openbao.org/docs/commands/operator/raft/), [Raft restore API 2.6.x](https://openbao.org/docs/2.6.x/api/system/storage/raft/), [Storage and backups](https://openbao.org/docs/concepts/storage/).
- OpenBao: [Operator init / Shamir](https://openbao.org/docs/commands/operator/init/), [AppRole](https://openbao.org/docs/auth/approle/), [Policies](https://openbao.org/docs/concepts/policies/), [Audit devices](https://openbao.org/docs/audit/).
- NIST: [SP 800-57 Part 1 Rev. 5 — gestión de claves](https://csrc.nist.gov/pubs/sp/800/57/pt1/r5/final), [SP 800-38D — GCM](https://csrc.nist.gov/pubs/sp/800/38/d/final). Referencias de diseño, no declaración de conformidad.
- Oracle 19c: [Gestión de keystore y claves TDE](https://docs.oracle.com/en/database/oracle/oracle-database/19/asoag/managing-keystore-and-tde-master-encryption-key.html), [Preguntas frecuentes TDE](https://docs.oracle.com/en/database/oracle/oracle-database/19/asoag/frequently-asked-questions-about-transparent-data-encryption.html).

**Decisión final de arquitectura:** priorizar la recuperación verificable sobre la mera capacidad de cifrar. No confundir redundancia, respaldos, custodia, autorización y cifrado: son controles complementarios, cada uno requiere evidencia propia.
