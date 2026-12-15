# Auditoría Java, OpenBao y Oracle

Base Git `43c74b8dfd9f0c81fc44c44616fecc92356517bc` con cambios locales preexistentes. El vertical relevante es UC-03. UC-02 y UC-04–07 aportan autorización, revocación, delegación y pesquisa. UC-01 conserva su alcance previo.

| Hallazgo | Severidad | Superficie revisada y problema original | Control y riesgo residual |
|---|---|---|---|
| H01 | Alta | El cliente relee el token de archivo, sin responsable declarado para su renovación y reemplazo. | Agent y emisor acotado. Indisponibilidad del emisor impide reautenticar. |
| H02 | Alta | El cliente asumía el campo de versión de la respuesta y las clases validaban el wrapper por separado. | Contrato de la versión fija y comparación de las tres versiones. Repetir contra cada versión candidata. |
| H03 | Crítica | Firma y datos de recuperación sin pin durable del clúster, evidencia o secuencia. | Contrato v2, raíz externa y pin Oracle. La revisión de evidencias físicas sigue bajo custodia humana. |
| H04 | Media-alta | El cliente materializaba la respuesta JSON con la DEK en claro como texto. | Reducir copias y limpiar buffers controlados. Cabeceras HTTP, proveedor JCA y memoria administrada retienen copias transitorias. |
| H05 | Crítica | Las comprobaciones de la KEK podían quedar obsoletas antes del commit. | Fila Oracle compartida, denegación en trigger y pin exacto al confirmar. El coordinador debe cerrar la fila antes de cambiar KEK o aprobación. |
| H06 | Alta | Revisar límites del sobre y autenticación de documento y versión antes de volver a usar el formato histórico. | JCA AES-256-GCM y validación de estructura antes de abrir. El UUID debe mantenerse inmutable y único por documento. |
| H07 | Alta | Rewrap de una fila, con lectura innecesaria del BLOB y sin vínculo transaccional con el gate. | Vista restringida, lote acotado, CAS y checkpoint por fila confirmada. Falta un ensayo conjunto con versiones recuperadas. |
| H08 | Alta | El fallo HTTP se agrupaba en una excepción genérica y coexistían reintentos de usuario sin límite de llamadas concurrentes. | Timeout, límite de respuesta y de concurrencia, clasificación agregada y backoff. Un 403 no permite distinguir por sí solo token vencido de ACL denegada. |
| H09 | Media-alta | El observatorio conservaba hitos del sobre anterior y evidencia de ejecución, sin medición suficiente del flujo Transit. | Actualización de evaluación y evidencia; faltan telemetría completa de operación y línea base. |

[Arquitectura](ARQUITECTURA-CRIPTOGRAFICA.md) · [Matriz de pruebas](MATRIZ-PRUEBAS.md) · [Plan](PLAN-REMEDIACION.md)
