# DDL del modelo 1.0 — aplicado en UNIJUDPDB

Oracle 19c. Estos scripts no están en el classpath de Flyway (`classpath:db/migration-oracle` sigue siendo V1–V6). El 15-12-2026 se aplicaron en el PDB `UNIJUDPDB` del contenedor `unijud-oracle`, de forma aditiva y sin vaciar el esquema. No se ejecutaron contra `CRYPTOPDB`. No contienen `DROP` ni `TRUNCATE`. Esta corrida no declara cumplimiento del concurso.

## Dónde vive cada tabla

`UNIJUD_APP` es la base central: dominios 1 a 6, `SECURITY_REVISION`, `HISTORIAL_SEGURIDAD` y las dos candidatas `OPERACION_CRIPTOGRAFICA` y `RESPALDO_RECUPERACION`. La revisión global y el historial de seguridad quedan en la misma transacción que el cambio de reglas (D153).

`AUDIT_OWNER` guarda `AUDITORIA_SEGURIDAD` y `AUDITORIA_DECISION_REGLA`. Los identificadores de causa y regla son opacos, sin clave foránea hacia `UNIJUD_APP`, para que la cuenta de auditoría no lea el expediente. `AUDIT_WRITER` solo inserta. `AUDIT_READER` solo lee. Esas cuentas ya existen en el legado; este DDL no las crea y no trae contraseñas.

## Orden, cuando haya respaldo verificable

Ese vaciado no se hizo. La corrida del 15-12-2026 completó el modelo encima del legado. Después, las ocho tablas Flyway V1–V6 de `UNIJUD_APP` pasaron a prefijo `OLD_` (`04-renombrar-legado.sql`). Un sinónimo de `UNIJUD_APP` conserva el nombre anterior para la aplicación. `flyway_schema_history` y la bitácora de `AUDIT_OWNER` conservan su nombre.

1. Vaciar `UNIJUD_APP` solo si esa instancia se puede borrar. Si no, crear un PDB nuevo y un `UNIJUD_APP` vacío. Ese paso no está en estos archivos.
2. `01-unijud-app.sql` con `CURRENT_SCHEMA = UNIJUD_APP`.
3. `02-audit-owner.sql` con `CURRENT_SCHEMA = AUDIT_OWNER`.
4. `03-seed-catalogo.sql` otra vez en `UNIJUD_APP`.

La semilla carga ocho roles, 39 permisos, la matriz exacta, catálogos técnicos y la fila génesis de `SECURITY_REVISION`. No carga causas, personas ni documentos. El usuario `semilla-modelo` tiene estado `SISTEMA`, proveedor `NINGUNO` y ningún rol: solo firma las filas de catálogo. No es una cuenta de acceso.

`05-cuentas-sinteticas.sql` agrega nueve sujetos `POC` y sus vigencias abiertas. No trae claves. `soporte-demo` no entra. El 15-12-2026 se aplicó en el `UNIJUD_APP` ya sembrado: 9 cuentas activas, 9 roles abiertos y 6 tribunales abiertos. No se reejecutaron `01` a `04`.

`unijud-reservados` queda registrada como KEK documental en estado `ACTIVA`. Las demás claves lógicas quedan en `PENDIENTE_ACL`. Este script no llama a OpenBao y no crea llaves.

## Qué no hace el DDL

Los ciclos del árbol de recursos, el solapamiento de vigencias cerradas y la inmutabilidad del expediente se controlan en la transacción de la aplicación. El índice único cubre solo la vigencia abierta y una sola raíz por causa. Una política `PUBLICADA` rechaza cambios de contenido mediante trigger; una versión nueva es otra fila.
