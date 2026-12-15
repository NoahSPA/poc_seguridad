# Puertas de calidad y seguridad

D196,D197. G01–G10 son IDs de referencia; conservar y mapear gates previos de la PoC, no renumerar silenciosamente (por ejemplo, un G5 existente podría cubrir otro alcance). Estados de gate derivados de pruebas/evidencia: PASS, FAIL, BLOCKED, NOT_EVALUATED, STALE; criterio aplicable no probado no es PASS. Ver `catalogos/gates.csv`.

| Gate | Criterio |
|---|---|
| G01 | Build y ejecución reproducibles de módulos, versiones/configuración y dependencias verificadas. |
| G02 | Identidad, RBAC, ámbito y matriz 8×39 verificados. |
| G03 | Default Deny, Deny Overrides, granularidad, delegación, revocación y búsqueda segura verificadas. |
| G04 | Inventario de campos sensibles y cifrado/AAD/índices/rotación verificados. |
| G05 | Hallazgos evaluados por aplicabilidad/exposición; riesgos inaceptables bloqueados. |
| G06 | Sin secretos expuestos; cuentas, TLS y configuración segura verificados. |
| G07 | Auditoría persistente, integridad/checkpoints y protección de evidencia verificadas. |
| G08 | Suite principal E2E y pruebas críticas vigentes aprobadas. |
| G09 | Restauración aislada integral, claves, reconciliación y RPO/RTO verificados. |
| G10 | Evidencia trazable, observatorio coherente, madurez calculada y riesgos visibles. |

## Criterios no negociables de aceptación (objetivos, no métricas medidas)

- Accesos indebidos observados en pruebas: 0; controles críticos verificados: 100%; pruebas críticas fallidas o bloqueadas: 0 (también no ejecutadas, omitidas o stale impiden aprobación).
- Cobertura de cifrado de campos sensibles inventariados: 100%; secretos expuestos: 0; vulnerabilidades críticas aplicables sin resolver: 0.
- Evidencias críticas trazables: 100%; integridad del punto restaurado: 100%; RPO laboratorio ≤15 min y RTO ≤60 min.

Excepciones de hallazgos no críticos requieren justificación, análisis de aplicabilidad, aprobación independiente, responsable, mitigación y vencimiento/revisión. Una excepción no convierte un fallo crítico en aprobado. No declarar cumplimiento total ASVS o producción segura solo con esta suite. Si falta evidencia, informar resultado parcial y riesgos; preservar observatorio honesto.
