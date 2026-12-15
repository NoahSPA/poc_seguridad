# Auditoría, observabilidad y evidencia

D155,D183,D185–D187,D191,D192. Separar logs técnicos, auditoría funcional, auditoría de seguridad, métricas, trazas y evidencia. No utilizar stdout de Spring como sustituto de auditoría persistente.

## Eventos obligatorios

| Dominio | Eventos |
|---|---|
| Identidad | Login éxito/fallo, bloqueo, expiración y cierre; cambios de estado. |
| PDP/PEP | PERMIT, DENY, NOT_APPLICABLE, INDETERMINATE; aplicación efectiva y entrega/cancelación. |
| Judicial | Crear, listar, buscar, ver, acceso directo, modificar, rectificar; documentos y exportaciones. |
| Administración | ALLOW/DENY, revocación/levantamiento, cambios de roles, permisos, grupos, ámbitos, delegación, aprobación/publicación/retirada. |
| Crypto | Cifrado/descifrado, éxito/fallo, rotación, rewrap, índices, accesos a clave, recuperación; no secretos. |
| DR/infra | Backups, restore, reconciliación, integridad, fallos de dependencia y configuración relevante. |

Correlación: eventId, correlationId, decisionId, actor opaco, acción, recurso/versión, UTC, revisión/generación, versiones políticas, rule IDs, resultado/motivo, etapa (decisión vs ejecución vs entrega), crypto estado, origen y hash. No registrar cuerpo HTTP de endpoints sensibles ni credenciales, tokens, shares, DEK, RUT, nombre, documento descifrado, criterios de búsqueda en claro. Minimizar y proteger metadatos y acceso a evidencias. Motivos administrativos sensibles cifrados. No usar etiquetas de métricas de alta cardinalidad con datos personales.

## Persistencia e integridad

Eventos append-only, escritor separado sin update/delete y lector acotado; denegaciones sobreviven rollback de negocio. Para éxito de escritura, persistencia de evidencia en transacción o mecanismo durable equivalente que garantice correspondencia; para lectura/descifrado, persistir autorización y evento requerido antes de liberar contenido, distinguir intento de entrega de confirmación. Si evidencia obligatoria falla, no completar operación protegida. Registrar incidente por canal separado cuando sea posible, no simular auditoría exitosa.

Encadenar hash de representación canónica versionada con identificador de secuencia y hash previo; gestionar concurrencia sin bifurcaciones. Firmar checkpoints/lotes mediante identidad `audit-signer`, conservar firma y clave pública/versión en custodia independiente y verificar orden, completitud, truncamiento y alteraciones respecto del checkpoint. Hash solo no impide reescritura privilegiada; intervalo no anclado es riesgo residual. Separar administración de claves y almacenamiento. Retención legal concreta pendiente de definición institucional; no purgar evidencias ordinariamente.

## Métricas y observabilidad

Contabilizar decisiones por acción/estado y razón agregada, latencia PDP y crypto, fallos Oracle/OpenBao/auditoría, revocaciones, errores de integridad, cobertura de cifrado, rotaciones/reindexación, restauración RPO/RTO, estado de pruebas y gates. Alertas por fallos, acceso anómalo, auditoría interrumpida, backup vencido según objetivo. Observatorio separado protegido: consultar evidencia autorizada y anonimizada, no usarlo para descubrir causas. No sustituir controles por monitoreo.

## Evidencias reproducibles

`evidence/runs/<run-id>/`: manifest, environment, checksums, unit, integration, e2e, authorization, cryptography, disaster-recovery, vulnerabilities, sbom, summary. `requirements/`, `architecture/`, `risk-register/`, `maturity/` para trazabilidad. Guardar commit, herramientas, versión de componentes, hash config no secreta, fixture sintético, test ID, esperado/observado, fecha, duración, exit code y artifacts. Firmar/validar manifest si aplica. Usar `plantillas/evidence.json` como ejemplo NOT_EXECUTED. Importar evidencias anteriores sin falsificar estado; marcar STALE cuando cambios afectan vigencia. Sin capturas como único respaldo de PASSED.

Referencias: [OWASP Logging](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html), [OWASP Authorization](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html). No declarar conformidad sin mapeo de requisitos y pruebas.
