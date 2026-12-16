# Informe de implementación — gobierno del modelo

Fecha de generación de la instantánea: consultar `observatory/data/governance.json` (`meta.generatedAt`). La huella del DDL versionado quedó en `meta.fingerprint`. El inventario contó 43 tablas al parsear `docs/security-baseline/ddl/01-unijud-app.sql`. Ese número no está fijo en el código de indicadores.

## Hecho

- Inventario, diff, huella SHA-256, publicación y validación en `scripts/data-governance/`.
- Sección Gobierno de Datos en el Observatorio, alimentada por la instantánea.
- Skill `database-model-governance` y regla en `AGENTS.md`.
- Workflow `Database Governance Gate`.
- Pruebas del mecanismo sobre DDL desechable en memoria, sin alterar el modelo definitivo.

## No verificado

- El modelo desplegado en Oracle. No se abrió sesión. El estado publicado es `NO_VERIFICADO`.
- La calidad semántica de las columnas. 338 columnas quedan como deuda explícita en `docs/data-governance/exceptions.json`.
- `AUDITORIA_SEGURIDAD` y `AUDITORIA_DECISION_REGLA` están en el diseño y no en el DDL de `UNIJUD_APP`. El hallazgo queda pendiente, alineado con la bitácora en `AUDIT_OWNER`.
- La cobertura de pruebas por tabla es 0 mientras las anotaciones no citen pruebas existentes.
- Las semillas cubren el catálogo y las cuentas sintéticas. Las demás tablas pueden figurar vacías sin que eso se presente como un caso de uso cubierto.

## Riesgo residual

Una excepción de deuda demasiado amplia puede ocultar una columna nueva si alguien la agrega al archivo de excepciones sin revisión. El gate no juzga la redacción de un propósito, solo su presencia y la igualdad de huellas.
