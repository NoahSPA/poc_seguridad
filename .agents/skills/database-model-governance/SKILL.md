---
name: database-model-governance
description: >
  Mantiene sincronizados el modelo de datos Oracle,
  las migraciones, las entidades del backend, el
  glosario, el diccionario de datos, los diagramas
  entidad-relación, los datos sintéticos, las pruebas
  y el Observatorio. Utilizar obligatoriamente al
  crear, modificar, eliminar o revisar estructuras
  de datos, relaciones, restricciones, persistencia,
  migraciones o reglas de seguridad asociadas.
---

# database-model-governance

## Reglas compartidas

Lee `AGENTS.md`, `SECURITY.md`, `docs/BASES-CONCURSO.md` y las decisiones de `docs/security-baseline/docs/03-DECISION-REGISTER.md` cuando existan. No sustituyas decisiones aprobadas. Solo datos sintéticos y el entorno aislado. No abras Oracle con credenciales de aplicación ni copies secretos a los artefactos publicados. No ejecutes `DROP` ni `TRUNCATE` sobre un entorno compartido. Una ausencia de evidencia queda como `NO_VERIFICADO` o `PENDIENTE_REVISION`.

El control determinista vive en `scripts/data-governance/`. Este skill lo orquesta. No dupliques el parser en el backend ni en el Observatorio.

## Cuándo actuar

Usa este skill al crear, modificar o eliminar tablas, columnas, claves, `UNIQUE`, `CHECK`, `NOT NULL`, valores por defecto, índices, secuencias, triggers, vistas, migraciones, entidades, repositorios de persistencia, clasificación, retención, cifrado, índices de búsqueda o generadores sintéticos. También cuando el modelo documentado y el DDL versionado no coincidan.

## Procedimiento

1. Inspecciona el DDL esperado en `docs/security-baseline/ddl/01-unijud-app.sql`, el diseño en `docs/security-baseline/docs/07-DATA-MODEL.md`, las anotaciones en `docs/data-governance/annotations.json` y el modelo publicado.
2. Evalúa impacto funcional, referencial, de persistencia, de semillas, de autorización, de reserva, de cifrado, de auditoría y de pruebas. Detén cualquier migración destructiva no autorizada.
3. Actualiza glosario, diccionario y anotaciones. Conserva el historial de estructuras retiradas en `docs/data-governance/published/history.json`.
4. Ajusta las semillas para que sigan siendo reproducibles y sin datos personales reales. No agregues filas solo para subir un indicador.
5. Publica con `pwsh scripts/data-governance.ps1 publish`. La vista del Observatorio lee `observatory/data/governance.json`. Una tabla nueva aparece sin editar componentes visuales.
6. Ejecuta `validate` y `verify`. `verify` no abre Oracle. Si no hay `docs/data-governance/deployed-snapshot.json`, el modelo desplegado permanece `NO_VERIFICADO`.
7. Deja el informe en `docs/data-governance/evidence/latest.json`: cambios, huella, revisión Git si existe, fallos y la limitación del entorno.

## Comandos

Desde la raíz, con PowerShell 7.4 o Node 20:

- `pwsh scripts/data-governance.ps1 inventory`
- `pwsh scripts/data-governance.ps1 diff`
- `pwsh scripts/data-governance.ps1 generate`
- `pwsh scripts/data-governance.ps1 validate`
- `pwsh scripts/data-governance.ps1 seed`
- `pwsh scripts/data-governance.ps1 verify`
- `pwsh scripts/data-governance.ps1 publish`
- `pwsh scripts/data-governance.ps1 status`

`generate` y `publish` escriben los mismos artefactos. El gate de CI ejecuta `validate` y no invoca un agente.

## Fuentes

| Modelo | Fuente |
| --- | --- |
| Esperado | DDL versionado de `UNIJUD_APP` |
| Desplegado | `deployed-snapshot.json`, solo si una sesión de lectura lo produjo |
| Documentado | `07-DATA-MODEL.md` y `annotations.json` |
| Publicado | `observatory/data/governance.json` |

La huella SHA-256 cubre tablas, columnas, nulabilidad, tipos y restricciones ordenadas. Comentarios SQL y la fecha de generación no la cambian.

## Oracle

`scripts/data-governance/oracle-inventory.sql` es de solo lectura sobre `USER_TABLES`, `USER_TAB_COLUMNS`, `USER_CONSTRAINTS`, `USER_CONS_COLUMNS`, `USER_INDEXES`, `USER_IND_COLUMNS`, `USER_SEQUENCES`, `USER_TRIGGERS`, `USER_TAB_COMMENTS` y `USER_COL_COMMENTS`. No lo ejecutes sin autorización. Su salida no reemplaza al DDL hasta guardarla como instantánea desplegada y volver a validar.

## Cierre

Una modificación del modelo no está terminada si `validate` falla, si la huella publicada difiere del DDL o si las pruebas del mecanismo en `scripts/data-governance/governance.test.mjs` fallan. La revisión humana de las descripciones sigue siendo obligatoria: la presencia automática no acredita calidad semántica.
