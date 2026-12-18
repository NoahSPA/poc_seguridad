# Evaluación de migración de identificadores UUID

- Fecha UTC: 2026-12-18
- Esquema inspeccionado: `UNIJUD_BACKUP`
- Esquema runtime protegido: `UNIJUD_APP`
- Estado: **BACKEND PREPARADO / MIGRACIÓN ORACLE PENDIENTE**

## Estado del backend

`ModeloIdentidad`, `ModeloRepositorio`, `ModeloServicio` y la suite del modelo
ya usan `String` para PK/FK, referencias de catálogo y UUID de documentos.
Las lecturas JDBC de identificadores usan `getString`, los binds son textuales
y la suite ya no usa `HEXTORAW` para buscar documentos.

Los únicos `byte[]` conservados en este corte son ciphertext, blobs cifrados,
nonces y hashes. No se modificó su semántica ni su representación.

Los IDs nuevos se generan como UUID canónico RFC 4122 v4. El JDK de la PoC no
ofrece UUIDv7 como API estándar; la adopción de UUIDv7 queda explícitamente
pendiente. Los IDs existentes no se regeneran.

El build Docker `docker build -f docker/image/Dockerfile -t
unijud-poc:uuid-backend .` terminó con código 0. La compilación incluyó 56
fuentes principales y 17 fuentes de prueba; el build por defecto no ejecuta
los tests (`Tests are skipped`).

## Hallazgo de base de datos

El esquema contiene identificadores `RAW(16)` en PK, FK y columnas de
auditoría distribuidos por el modelo judicial, autorización, documentos y
políticas. También existen `RAW(12)`, `RAW(32)` y otros campos binarios que
son datos criptográficos y quedan explícitamente fuera de esta migración.

Por tanto, todavía no se debe cambiar el tipo físico: el backend ya está
preparado, pero `UNIJUD_BACKUP` aún requiere la migración Oracle coordinada.

## Criterio de seguridad

No se ejecutó ninguna conversión destructiva sobre `UNIJUD_BACKUP` ni sobre
`UNIJUD_APP`. El respaldo lógico permanece disponible y el runtime original
no fue alterado.

## Orden obligatorio

1. Crear una migración Oracle que preserve los valores existentes,
   restricciones, índices, FK, triggers y nulabilidad.
2. Ejecutar esa migración exclusivamente en `UNIJUD_BACKUP`.
3. Ejecutar `mvn clean verify`, pruebas E2E y validación de integridad.
4. Solo con evidencia aprobada, planificar la migración de `UNIJUD_APP`.

## Alcance de la conversión

Se convertirán únicamente columnas `RAW(16)` que representan identificadores.
No se convertirán nonces, hashes, ciphertext ni claves binarias (`RAW(12)`,
`RAW(32)`, `RAW(40)` u otros tamaños criptográficos). El valor existente se
deberá representar como UUID canónico con guiones; generar nuevos UUIDv7 es
una decisión distinta y no debe sustituir silenciosamente las claves
existentes.

## Verificación del respaldo

La conexión directa como `UNIJUD_BACKUP` fue exitosa y devolvió:

| Tabla | Filas |
|---|---:|
| `CAUSA` | 68 |
| `CAUSA_VERSION` | 107 |
| `USUARIO` | 26 |
| `AUDITORIA_SEGURIDAD` | 61 |
| `DOCUMENTO` | 16 |
| `DOCUMENTO_VERSION` | 25 |

El clon contiene 47 tablas.

## Iteración de migración 2026-12-18

Se ensayó la conversión únicamente en `UNIJUD_BACKUP`. La conversión de tipos
alcanzó temporalmente `RAW16=0` y `VARCHAR2(36)=143`, pero la reconstrucción
de relaciones dejó solo 4 FK de las 95 existentes. El resultado fue rechazado
por el gate de integridad y no se considera válido.

El esquema fue restaurado desde `unijud_app_backup_20261218.dmp`; `UNIJUD_APP`
no fue tocado. Los privilegios temporales de migración fueron retirados.

Estado actual: **PENDIENTE**, con el esquema de respaldo restaurado al corte
original. La siguiente implementación debe capturar correctamente las FK con
`DBMS_METADATA` usando `REF_CONSTRAINT`, preservar también las relaciones
referenciadas por `CASCADE` y verificar 95/95 antes de aceptar.

## Iteración corregida

La segunda ejecución capturó las FK con `REF_CONSTRAINT` y recreó primero las
PK/UK antes de las relaciones referenciales. Resultado sobre
`UNIJUD_BACKUP`:

- `RAW(16)`: 0 columnas.
- `VARCHAR2(36)`: 143 columnas (141 convertidas; 2 ya eran textuales).
- PK habilitadas: 47/47.
- FK habilitadas: 95/95.
- Índices inválidos: 0.
- Conteos conservados: `CAUSA=68`, `DOCUMENTO=16`,
  `DOCUMENTO_VERSION=25`.
- Arranque real del backend contra Oracle migrado: exitoso.
- HTTP raíz: 200.
- Ruta protegida sin sesión: 401.

El esquema migrado fue validado como clon de trabajo. Sigue pendiente
formalizar esta operación como migración reproducible de Flyway y aplicar la
misma transformación a `UNIJUD_APP`; hasta entonces el OK completo del cambio
de modelo no se declara.

Se agregó `V9__uuid_textual_identificadores.sql` con el algoritmo corregido:
captura FK mediante `REF_CONSTRAINT`, recreación ordenada de PK/UK antes de
FK, restauración de índices y validación de nulabilidad. La imagen
`unijud-poc:uuid-backend-v9` compiló correctamente. Falta ejecutar V9 sobre un
clon todavía RAW(16) para demostrar la reproducibilidad desde cero; el clon
actual ya está migrado y por eso V9 sería un no-op allí.

## Cierre de la migración

La ejecución final se completó sobre `UNIJUD_APP` después de corregir el
orden de constraints, la idempotencia de `NOT NULL`, las FK ya existentes y
los índices internos LOB. Resultado:

- `RAW(16)=0`.
- `VARCHAR2(36)=143`.
- PK habilitadas: `47/47`.
- FK habilitadas: `95/95`.
- Índices inválidos: `0`.
- Auxiliares `UUID_MIG_*`: `0`.
- Flyway V9: `success=1`.
- `unijud-app`: `healthy`.
- Privilegios temporales: retirados.

Estado: **VERIFICADO para la PoC Oracle aislada**. Los datos criptográficos
binarios no fueron convertidos.
