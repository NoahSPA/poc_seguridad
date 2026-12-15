# Registro inicial de riesgos y excepciones

D188,D202. Riesgos candidatos de arquitectura, no hallazgos verificados del repositorio. Asignación de responsables por función propuesta; confirmar personas y criticidad tras inventario. Estado inicial ABIERTO/NO EVALUADO; no inventar probabilidad ni impacto observado.

| ID | Riesgo | Mitigación / responsable propuesto |
|---|---|---|
| R01 | Acceso por política global mal delimitada | ámbito, simulación, doble control y pruebas / seguridad |
| R02 | Escalada indirecta por grupos/roles | control de efecto final y aprobación independiente / seguridad |
| R03 | Permisos obsoletos durante sesión o carrera | revisión, revalidación, límites temporales / backend |
| R04 | Inferencia de existencia o igualdad vía índices/metadatos/tiempos | filtro de criterios, rate limits, minimización; residual explícito / seguridad y datos |
| R05 | Backend con capacidad decrypt comprometido | identidades técnicas, mínimo privilegio, aislamiento, monitoreo; residual / plataforma |
| R06 | Pérdida de claves o shares | custodia 3/5, backup compatible, DR / custodios |
| R07 | Backup Oracle incompatible con clave/versión | manifiesto y restauración verificable / DBA y crypto |
| R08 | Restauración de autorizaciones revocadas | reconciliación y bloqueo hasta aprobación / seguridad |
| R09 | Reescritura de auditoría o truncamiento | checkpoint firmado y custodia externa / auditoría |
| R10 | Exposición en logs, temporales, exports o backups | sanitizar, cifrar, TTL y ACL / backend y plataforma |
| R11 | Migración destruye historia o deja plaintext | inventario, backup, migración aditiva y controles / DBA |
| R12 | AAD/formatos incompatibles con versión efectiva | prueba de capacidades y alternativa revisada / crypto |
| R13 | Documentos grandes / AEAD segmentado incorrecto | biblioteca revisada, pruebas de integridad y memoria / backend |
| R14 | Vulnerabilidades aplicables de dependencias o build | SCA, SBOM, evaluación de exposición / desarrollo seguro |
| R15 | Observatorio muestra éxito ficticio u obsoleto | evidencia trazable, estados y freshness / observatorio |
| R16 | Permisos adicionales no aprobados (existencia/aprobación/historial/observatorio) | mapeo explícito, bloquear si no hay capacidad / seguridad |
| R17 | Plazo de demo induce atajos | priorizar vertical slice, declarar bloqueos; gates no compensables / equipo |
| R18 | Retención y atribuciones legales no definidas para producción | confirmar autoridad institucional y requisitos jurídicos / responsable funcional |

Cada riesgo debe incorporar propietario real, fecha, evidencia, activo/amenaza, impacto/probabilidad, mitigación, riesgo residual, fecha de revisión y estado. Excepción: ID, hallazgo, aplicabilidad, motivo, control compensatorio, aprobador independiente, expiración y evidencia. No aceptar como excepción un fallo crítico para declarar gate PASS. El agente no concede excepciones ni modifica la arquitectura por sí solo.
