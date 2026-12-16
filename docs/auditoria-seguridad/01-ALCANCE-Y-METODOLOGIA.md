# Alcance y metodología

Auditoría independiente de lectura sobre la PoC UNIJUD. Se generaron informes y datos en este directorio y una vista de dictamen en el observatorio. No se modificaron políticas, esquemas, controles ni umbrales de gates.

## Dentro de alcance

Bases (`docs/BASES-CONCURSO.md`), `SECURITY.md`, plan, ADR citados por los hallazgos, código de `features/modelo` y `ReservadoOperativo`, catálogo del observatorio, evidencias ya publicadas en `evidence/` y probes locales ya corridos el 15-12-2026.

## Fuera de alcance

Certificación ASVS, ISO 27001, NIST o SLSA. Producción judicial. MAO/APISIX. Reejecución de SEC-001 a SEC-035. `ModeloCasosTest` contra el PDB compartido. Restauración de respaldos. Escaneo de secretos nuevo. Navegador.

## Método

Fase A: línea base `evidence/baseline-initial.json`. Fase B: requisitos atómicos en `data/cumplimiento.json`. Fase C: lectura de código. Fase D: probes ya existentes (JCA y evaluador en memoria) más la relectura de `descargar` y `nuevaVersionDocumento`. Fase E: contraste entre plan, código y evidencia. Fase F y G: plan de remediación; reauditoría sin cambios que cerrar.

## Referencias usadas como criterio, no como conformidad

OWASP ASVS y API Security Top 10, NIST SP 800-38D, SP 800-57 y SP 800-218, CWE-345, CWE-682, CWE-770 y CWE-778. No se declaró conformidad de ningún estándar.

## Independencia

Esta pasada no implementa las correcciones. El registro `docs/PROGRESS.md` afirma pruebas Oracle del modelo a las 18:45 UTC; aquí constan como ajenas y no reejecutadas.
