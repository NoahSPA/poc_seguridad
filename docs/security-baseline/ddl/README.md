# DDL del modelo 1.0 — aplicado en UNIJUDPDB

Oracle 19c. El classpath vigente de Flyway conserva únicamente V7–V8, que mantienen cambios compatibles sobre el modelo actual. El 18-12-2026 se retiró el legado V1–V6 del Oracle aislado: se eliminaron sus ocho tablas `OLD_*`, los sinónimos históricos y sus seis filas del historial Flyway. No se ejecutaron contra `CRYPTOPDB`. Esta limpieza no declara cumplimiento del concurso.

## Dónde vive cada tabla

`UNIJUD_APP` es la base central: dominios 1 a 6, `SECURITY_REVISION`, `HISTORIAL_SEGURIDAD` y las dos candidatas `OPERACION_CRIPTOGRAFICA` y `RESPALDO_RECUPERACION`. La revisión global y el historial de seguridad quedan en la misma transacción que el cambio de reglas (D153).

Las referencias a `AUDIT_OWNER`, `AUDIT_WRITER` y `AUDIT_READER` en este directorio describen un diseño histórico/productivo propuesto. En el runtime vigente de la PoC, `AUDITORIA_SEGURIDAD` pertenece a `UNIJUD_APP` y la aplicación usa exclusivamente ese modelo centralizado. La segregación de cuentas queda pendiente para producción y no debe confundirse con una verificación de la PoC.

## Orden, cuando haya respaldo verificable

La corrida del 18-12-2026 completó la limpieza del legado en el Oracle aislado. Ya no existen las ocho tablas `OLD_*` ni los sinónimos que conservaban sus nombres antiguos. El historial Flyway conserva V7–V8, que son las migraciones vigentes; la bitácora de auditoría continúa centralizada en `UNIJUD_APP`.

1. Vaciar `UNIJUD_APP` solo si esa instancia se puede borrar. Si no, crear un PDB nuevo y un `UNIJUD_APP` vacío. Ese paso no está en estos archivos.
2. `01-unijud-app.sql` con `CURRENT_SCHEMA = UNIJUD_APP`.
3. `02-audit-owner.sql` con `CURRENT_SCHEMA = AUDIT_OWNER`.
4. `03-seed-catalogo.sql` otra vez en `UNIJUD_APP`.

La semilla carga ocho roles, 39 permisos, la matriz exacta, catálogos técnicos y la fila génesis de `SECURITY_REVISION`. No carga causas, personas ni documentos. El usuario `semilla-modelo` tiene estado `SISTEMA`, proveedor `NINGUNO` y ningún rol: solo firma las filas de catálogo. No es una cuenta de acceso.

`05-cuentas-sinteticas.sql` agrega nueve sujetos `POC` y sus vigencias abiertas. No trae claves. `soporte-demo` no entra. El 15-12-2026 se aplicó en el `UNIJUD_APP` ya sembrado: 9 cuentas activas, 9 roles abiertos y 6 tribunales abiertos. No se reejecutaron `01` a `04`.

`unijud-reservados` queda registrada como KEK documental en estado `ACTIVA`. Las demás claves lógicas quedan en `PENDIENTE_ACL`. Este script no llama a OpenBao y no crea llaves.

## Qué no hace el DDL

Los ciclos del árbol de recursos, el solapamiento de vigencias cerradas y la inmutabilidad del expediente se controlan en la transacción de la aplicación. El índice único cubre solo la vigencia abierta y una sola raíz por causa. Una política `PUBLICADA` rechaza cambios de contenido mediante trigger; una versión nueva es otra fila.
