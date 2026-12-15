# Modelo relacional Oracle 19c — diseño físico de referencia

D139–D158. Este es el inventario candidato de 43 tablas distribuidas en siete dominios, no DDL aplicado. Reutilizar las estructuras existentes cuando satisfagan semántica e integridad. Dos candidatas adicionales de criptografía se describen al final. No crear objetos automáticamente. Separación lógica no obliga a siete esquemas físicos.

## Convenciones

IDs de entidad `RAW(16)` (UUID opaco), catálogo `NUMBER(10,0)`, códigos `VARCHAR2(100 CHAR)`, revisión/versión `NUMBER(19,0)`, fechas `TIMESTAMP(6) WITH TIME ZONE`, boolean `NUMBER(1,0)` + CHECK, ciphertext BLOB o VARCHAR2/CLOB según tamaño y formato, índice HMAC `RAW(32)` (decodificar salida del proveedor). FK mismo tipo que PK. UTC, intervalos [inicio, fin), fin nulo si indefinido. IDs opacos no son autorización. Sin valores sensibles en claro, defaults ni índices convencionales. Columnas de auditoría mínimas por entidad: actor, fecha, motivo protegido según sensibilidad. No asumir que todo metadato puede cifrarse sin afectar evaluación.

## Diccionario resumido (43 candidatas)

PK de cada tabla: ID propio salvo control global y tablas puente cuando convenga. Las FK indicadas son conceptuales; nombres reales por inventario. Atributos de vigencia incluyen inicio, fin, revocación/estado y responsable cuando corresponda. Toda modificación efectiva de seguridad debe registrar historia y revisión.

### 1. Identidad y RBAC (5)

| Tabla | Campos / relaciones y restricciones |
|---|---|
| USUARIO | ID_USUARIO, proveedor+subject autenticado único, estado, fechas. No FK a PERSONA. No almacenar credenciales en claro. |
| ROL | ID_ROL, código único, nombre, descripción, estado. |
| PERMISO | ID_PERMISO, código único, dominio, operación reconocida, estado. |
| USUARIO_ROL | ID, FK usuario/rol/ámbito, vigencia, asignador. Sin solapamiento equivalente. |
| ROL_PERMISO | ID, FK rol/permiso, vigencia, asignador. Sin solapamiento equivalente. |

### 2. Organización (7)

| Tabla | Campos / relaciones |
|---|---|
| COMPETENCIA | ID, código único, descripción, estado. |
| TRIBUNAL | ID, código único, descripción, estado. |
| TRIBUNAL_COMPETENCIA | FK tribunal y competencia, vigencia, UNIQUE de combinación según versionamiento. Un tribunal puede ejercer varias competencias. |
| USUARIO_TRIBUNAL | FK usuario y tribunal, vigencia, asignador. No concede permisos automáticamente. |
| GRUPO | ID, código, nombre, FK ámbito, estado. |
| GRUPO_USUARIO | FK grupo/usuario, vigencia, asignador. Control de beneficio indirecto. |
| AMBITO | ID, tipo GLOBAL/COMPETENCIA/TRIBUNAL, FK opcionales coherentes con tipo, vigencia si procede. No combinar IDs incompatibles; validar par tribunal-competencia. |

### 3. Dominio judicial (11)

| Tabla | Campos / relaciones |
|---|---|
| CAUSA | ID_CAUSA, FK creador, fecha creación, ID_VERSION_VIGENTE, VERSION_REGISTRO (optimistic lock). |
| CAUSA_VERSION | ID_CAUSA_VERSION, FK causa, NUM_VERSION, tribunal/competencia (FK compuesta válida), tipo/estado, RIT/RUC/carátula/descripción cifrados, fecha ingreso según clasificación, fecha vigencia/registro, actor, motivo cifrado. |
| TIPO_CAUSA | ID, código, descripción; dependencia competencia si procede. |
| ESTADO_CAUSA | ID, código, descripción; estados reconocidos por condiciones. |
| PERSONA | ID_PERSONA permanente, tipo natural/jurídica, fecha creación, estado; sin RUT como PK. |
| PERSONA_VERSION | ID_PERSONA_VERSION, FK persona, NUM_VERSION, RUT/nombres/apellidos/razón social/nacimiento/motivo cifrados, vigencia civil y registro, actor. No propagar cambios. |
| CAUSA_PERSONA | ID_CAUSA_PERSONA, FK causa/persona, referencia versión procesal vigente, estado/creación. |
| CAUSA_PERSONA_VERSION | ID versión, FK participación, ID_PERSONA redundante controlada, FK versión civil de esa persona, calidad procesal, domicilio/email/teléfono/motivo cifrados, fechas y actor. |
| TIPO_PARTICIPACION | ID, código, descripción (demandante, demandado, abogado, representante, testigo, víctima, imputado, perito, tercero: candidatos). No roles de acceso. |
| DOCUMENTO | ID, FK causa, creador, fecha, referencia versión vigente. |
| DOCUMENTO_VERSION | ID versión, FK documento, número, nombre cifrado, ciphertext BLOB o referencia privada, DEK envuelta, referencia KEK/versión, formato y AAD versionados, clasificación, integridad, actor y fechas. |

### 4. Recursos y políticas (9)

| Tabla | Campos / relaciones |
|---|---|
| RECURSO_PROTEGIDO | ID_RECURSO, FK causa y padre de misma causa, tipo, clasificación, FK participación/documento cuando aplique, código campo, estado. Raíz única; sin ciclos; historial de clasificación/jerarquía. |
| TIPO_RECURSO | ID, código y tipos padres/hijos reconocidos (causa, identificación, carátula, personas, persona, campo, documentos, documento, actuaciones, actuación). |
| CLASIFICACION_SEGURIDAD | ID, código, descripción; RESTRINGIDO mínimo, CONFIDENCIAL, RESERVADO, ALTAMENTE_SENSIBLE son catálogo técnico candidato. |
| POLITICA_RESERVA | ID, código único, propósito y referencia de versión publicada. |
| POLITICA_RESERVA_VERSION | ID, FK política, número, estado, hash de contenido, vigencia, aprobación/publicación, autor; inmutable publicada. |
| POLITICA_ALCANCE | ID, FK versión política, tipo, filtros opcionales competencia, tribunal, tipo causa, clasificación, tipo recurso, causa, recurso/campo. AND en fila, OR entre filas; conjuntos mediante múltiples filas. |
| REGLA_ACCESO | ID, FK versión política y/o recurso según origen, tipo destinatario, FK usuario/rol/tribunal/grupo, ámbito destinatario, efecto ALLOW/DENY, heredable, fechas inicio/fin/revocación, otorgante, revocante, motivo cifrado, referencia regla anterior. |
| REGLA_ACCESO_PERMISO | FK regla y permiso (o acción reconocida mapeada), combinación única. Al menos una acción válida por regla. |
| REGLA_ACCESO_CONDICION | ID, FK regla, tipo de condición reconocido, operador y valor tipado/validado (estado procesal, vigencia, pertenencia), composición explícita. Sin código ejecutable. |

### 5. Administración y delegación (5)

| Tabla | Campos / relaciones |
|---|---|
| AUTORIDAD_DELEGACION | ID, FK asignación rol y ámbito, destinatarios/tipos de recursos y sensibilidad delegables, vigencia, responsable. |
| DELEGACION_PERMISO | FK delegación y permiso/acción reconocida, combinación única, restricciones de alcance. |
| SOLICITUD_SEGURIDAD | ID, solicitante, operación tipada, payload protegido, hash canónico, estado, expiración, revisión, resultado de ejecución e idempotency key. |
| SOLICITUD_APROBACION | ID, FK solicitud, aprobador distinto de solicitante, decisión, hash/version exactos, fecha y motivo protegido. |
| POLITICA_APROBACION | ID, operación crítica, ámbito, condiciones, versión, vigencia, requerimiento de independencia. |

### 6. Protección criptográfica (2)

| Tabla | Campos / relaciones |
|---|---|
| CLAVE_REFERENCIA | ID, código lógico, propósito, proveedor, mount/referencia externa, identidad de clave/ambiente, estado. Nunca material secreto. |
| INDICE_CIEGO | ID, FK recurso, versión de datos (causa/participación y versión civil para búsquedas históricas cuando corresponda), campo, RAW(32) HMAC, referencia clave, versión clave y normalización; unicidad por recurso/versión/campo/clave/normalización. |

La vinculación de índice a versión civil es detalle técnico necesario para D99/D152, no una nueva operación. Diseñar FKs exactas y guardas de pertenencia; no exponer enlaces históricos por fuera de permisos. Si los índices de identidad requieren recurso separado del árbol de causa, validar modelo antes de implementar. No crear un endpoint de personas global que eluda la reserva.

### 7. Auditoría y consistencia (4)

| Tabla | Campos / relaciones |
|---|---|
| SECURITY_REVISION | fila control global, generación (tras recuperación), NUM_REVISION monotónica dentro de generación, fecha, operación. |
| HISTORIAL_SEGURIDAD | ID, tipo entidad, ID opaco, versión/intervalo antes y después o referencia de eventos, actor, fecha, motivo protegido, revisión. Historia reproducible de roles, grupos, atributos, reglas y delegaciones. |
| AUDITORIA_SEGURIDAD | ID evento, correlación/decisión, actor, recurso/versión, acción, resultado, motivo, revisión y versiones políticas, fecha, estado criptográfico, hash anterior y propio, lote. |
| AUDITORIA_DECISION_REGLA | FK evento y referencia regla/version, efecto y aplicabilidad, evidencia de fundamento sin datos sensibles. |

Candidatas adicionales (bloque 5): `OPERACION_CRIPTOGRAFICA` (job de rotación/reindexación, estado, conteo, versión, checkpoints, evidencia) y `RESPALDO_RECUPERACION` (manifiesto DR, inventario, hashes, versiones, RPO/RTO y verificación). Reutilizar infraestructura de operaciones/evidencias si existe. No incluir backups reales.

## Relaciones clave

```mermaid
erDiagram
    USUARIO ||--o{ USUARIO_ROL : posee
    ROL ||--o{ USUARIO_ROL : asignado
    AMBITO ||--o{ USUARIO_ROL : limita
    ROL ||--o{ ROL_PERMISO : habilita
    PERMISO ||--o{ ROL_PERMISO : define
    USUARIO ||--o{ GRUPO_USUARIO : pertenece
    GRUPO ||--o{ GRUPO_USUARIO : contiene
    USUARIO ||--o{ USUARIO_TRIBUNAL : pertenece
    TRIBUNAL ||--o{ USUARIO_TRIBUNAL : organiza
    TRIBUNAL ||--o{ TRIBUNAL_COMPETENCIA : ejerce
    COMPETENCIA ||--o{ TRIBUNAL_COMPETENCIA : define
    CAUSA ||--|{ CAUSA_VERSION : conserva
    TRIBUNAL_COMPETENCIA ||--o{ CAUSA_VERSION : ubica
    CAUSA ||--o{ CAUSA_PERSONA : vincula
    PERSONA ||--o{ CAUSA_PERSONA : participa
    PERSONA ||--|{ PERSONA_VERSION : versiona
    CAUSA_PERSONA ||--|{ CAUSA_PERSONA_VERSION : versiona
    PERSONA_VERSION ||--o{ CAUSA_PERSONA_VERSION : referencia
    CAUSA ||--o{ DOCUMENTO : contiene
    DOCUMENTO ||--|{ DOCUMENTO_VERSION : versiona
    CAUSA ||--|{ RECURSO_PROTEGIDO : protege
    RECURSO_PROTEGIDO o|--o{ RECURSO_PROTEGIDO : padre
    RECURSO_PROTEGIDO o|--o{ REGLA_ACCESO : delimita
    POLITICA_RESERVA ||--|{ POLITICA_RESERVA_VERSION : versiona
    POLITICA_RESERVA_VERSION ||--o{ POLITICA_ALCANCE : delimita
    POLITICA_RESERVA_VERSION o|--o{ REGLA_ACCESO : contiene
    REGLA_ACCESO ||--|{ REGLA_ACCESO_PERMISO : acciones
    REGLA_ACCESO ||--o{ REGLA_ACCESO_CONDICION : condiciones
    USUARIO_ROL ||--o{ AUTORIDAD_DELEGACION : habilita
    SOLICITUD_SEGURIDAD ||--o{ SOLICITUD_APROBACION : requiere
```

## Restricciones físicas y transaccionales

| Regla | Mecanismo de referencia |
|---|---|
| Códigos únicos, FK existentes, no null en componentes obligatorios | PK, UNIQUE, NOT NULL, FK, CHECK |
| Versiones por entidad únicas; pointer vigente de la misma entidad | UNIQUE(parent, num_version), FK compuesta(parent, id_version), transacción de creación/activación; contemplar circularidad de FK de forma revisada |
| Participación y versión civil de la misma persona | FK compuesta (ID_PERSONA, ID_PERSONA_VERSION) + FK compuesta (ID_CAUSA_PERSONA, ID_PERSONA) y NOT NULL |
| Recurso padre/documento/participación de misma causa | FKs compuestas (ID_CAUSA, ID_RECURSO_PADRE), (ID_CAUSA, ID_DOCUMENTO), (ID_CAUSA, ID_CAUSA_PERSONA) según tipo; CHECK de referencias por tipo |
| Una raíz por causa | Índice único condicional para ID_CAUSA cuando padre nulo, más transacción que garantiza existencia |
| Sin ciclos | Validar ancestros y cambios concurrentes mediante bloqueo consistente de la causa; CHECK simple no basta |
| Vigencias válidas y sin solapamientos equivalentes | CHECK fin>inicio; control transaccional con bloqueo por clave de relación para intervalos; no confiar en UNIQUE simple para solapamiento |
| Exactamente un destinatario | CHECK por tipo, columnas mutuamente excluyentes; TODOS no tiene FK de sujeto; ámbito validado por separado |
| Origen de regla y alcance | CHECK/FK: directa requiere recurso; política requiere versión y alcance válido; si ambos presentes, su intersección debe ser explícita, sin alcance accidentalmente global |
| Política publicada inmutable | Privilegios/servicio y restricciones de transición; nueva versión, no sobrescribir |
| Historial | Versiones de payload inmutables; activación/cierre de vigencias auditada; rewrap cambia envoltura criptográfica sin cambiar contenido lógico/versionamiento judicial; historial de rotación separado |
| Cambios de acceso | Incrementar revisión global en misma transacción; considerar expiraciones sin cambio de fila |
| Auditoría | append-only, cuenta escritora sin UPDATE/DELETE, checkpoint independiente; denegaciones sobreviven rollback |

Ejemplo DDL ilustrativo, **no ejecutar directamente**; adaptar a tablas y constraints reales:

```sql
ALTER TABLE PERSONA_VERSION ADD CONSTRAINT UK_PERSONA_VERSION
  UNIQUE (ID_PERSONA, ID_PERSONA_VERSION);
ALTER TABLE CAUSA_PERSONA_VERSION ADD CONSTRAINT FK_CPV_PERSONA_VERSION
  FOREIGN KEY (ID_PERSONA, ID_PERSONA_VERSION)
  REFERENCES PERSONA_VERSION (ID_PERSONA, ID_PERSONA_VERSION);
-- Ambas columnas NOT NULL; agregar FK de participación y persona.
```

## Índices propuestos

USUARIO_ROL(usuario, rol, ámbito); ROL_PERMISO(rol, permiso); GRUPO_USUARIO(usuario, grupo); USUARIO_TRIBUNAL(usuario, tribunal); CAUSA_VERSION(tribunal, competencia, estado); CAUSA_PERSONA(causa, persona); PERSONA_VERSION(persona, versión); RECURSO_PROTEGIDO(causa, padre); REGLA_ACCESO(recurso, efecto) y (política, destinatario); INDICE_CIEGO(campo, clave, versión clave, normalización, HMAC); AUDITORIA_SEGURIDAD(usuario, fecha) y (recurso, fecha). Revisar FKs e índices reales y planes de ejecución. Sin indexar PII plaintext.

## Consistencia y cuentas

READ COMMITTED por sí solo no garantiza un snapshot común para múltiples sentencias. Implementar estrategia de revisión/lectura consistente y revalidación actual según doc 06. Separar propietario, migración, aplicación DML, administración seguridad, escritor y lector auditoría. Sin DBA para cuentas ordinarias ni DELETE auditoría. Validar GRANT reales; no confiar solo en documentación.

## Migración y prueba

Inventario → mapear reutilizar/modificar/crear → respaldar y probar restauración → DDL aditivo revisado → backfill controlado, cifrado e indexado → validar constraints y conteos/integridad sin PII → cortar lecturas/escrituras antiguas → verificación regresión. Oracle DDL puede realizar commit implícito: no prometer rollback transaccional de toda migración; definir recuperación/forward-fix por paso. Reejecución segura mediante herramienta de migración y registro de versión, no ocultar errores. Eliminar columnas plaintext o residuos de migración solo tras aprobación y plan de backups/retención. No DROP/TRUNCATE sin autorización. BD-01–18 obligatorios.
