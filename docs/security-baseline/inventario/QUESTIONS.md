# Preguntas

La realineación de roles, la base central y las claves del mismo Transit ya están decididas. D71 y D95 siguen **PROPUESTA_PENDIENTE** y no entran al DDL. No queda una pregunta abierta antes del respaldo.

## Cerrada — `UNIJUD_APP` es la base central

Decisión del 15-12-2026. El modelo 1.0 nace vacío en `UNIJUD_APP`, con historia Flyway nueva. No se parchean `causa_publica`, `perfil_judicial` ni el resto de V1–V6.

Orden previsto para vaciar o recrear el esquema. Ese vaciado no se ejecutó:

1. Respaldo verificable antes de borrar nada.
2. Si se puede vaciar el `UNIJUD_APP` central, se retiran sus objetos legado y se aplica el DDL desde cero, con semillas sintéticas nuevas.
3. Si esa instancia no se puede borrar, se crea un PDB nuevo desde cero, con un `UNIJUD_APP` vacío, y la aplicación del modelo apunta a ese PDB. El usuario viejo no se altera y deja de ser el destino.

`AUDIT_OWNER`, `AUDIT_WRITER` y `AUDIT_READER` siguen separados. OpenBao y `CRYPTO_OWNER` no se vacían. No hay ETL desde las tablas legado.

## Cerrada — claves en el mismo Transit

`unijud-reservados` es la KEK documental y queda en el catálogo como `ACTIVA`. No se recrea ni se borra. Las demás claves lógicas quedan registradas en `PENDIENTE_ACL` dentro de `03-seed-catalogo.sql`. OpenBao no fue llamado. Cada clave se crea en el mismo clúster 2.7.3 cuando su ACL esté probada.

No quedan preguntas de arquitectura abiertas antes del respaldo. El 15-12-2026 el DDL del modelo 1.0 quedó aplicado en `UNIJUDPDB`: `01` se reanudó desde `CAUSA_PERSONA`, `02` ya estaba aplicado y no se repitió, y `03` cargó el catálogo. Las ocho tablas Flyway V1–V6 quedaron como `OLD_*`, con sinónimo al nombre anterior. Esto no declara cumplimiento del concurso.
