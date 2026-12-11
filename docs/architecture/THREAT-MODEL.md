# Modelo inicial de amenazas STRIDE

Alcance de la PoC del concurso y sus siete casos de uso. Usar los [flujos F1–F6](DATA-FLOW.md) para identificar fronteras. Activos principales: credenciales y sesiones, metadatos y contenido reservado, grants, KEK/DEK, eventos forenses y artefactos de build. La [matriz](../security/ASVS-MATRIX.md) conserva cobertura y estado de evidencia. Las pruebas son locales y de regresión de controles.

| ID | STRIDE y frontera | Amenaza | Control y verificación prevista | Riesgo residual |
| --- | --- | --- | --- | --- |
| A01 | Suplantación, F1/F2 | Acceso con sesión ausente, vencida o de otro ciclo | Sesión opaca, renovación, cookie restringida y cierre servidor. SEC-001/002/013 y expiración. | Compromiso del navegador, credencial compartida, MFA pendiente. |
| A02 | Manipulación, F1 | Operaciones inválidas o no autorizadas iniciadas desde el navegador | CSRF, método HTTP, DTO mínimo, validación y desafío de posesión para sensibles. SEC-014/015/016/027. | Acciones en origen por un navegador comprometido. |
| A03 | Elevación y divulgación, F1/F3 | Acceso a causa, documento o función de otro ámbito | PEP/PDP por objeto y función, DTO mínimo, denegación segura. SEC-003–007/028/030. | Política incorrecta o clasificación defectuosa de datos fuente. |
| A04 | Elevación, F3 | Grant vigente fuera de alcance, persistencia tras revocación o auto-otorgamiento | Alcance, autoridad actual, TTL, revocación y evento atómico. SEC-008–012/029/031. | Solicitudes en vuelo y pérdida concurrente de autoridad. |
| A05 | Divulgación y manipulación, F3/F4 | Lectura de reservado desde BD o liberación de contenido con integridad inválida | AES-GCM envelope y KEK fuera de BD. SEC-017–019/033. | Control total del proceso o del proveedor de claves. |
| A06 | Repudio, F5 | Pérdida o alteración de la evidencia de acceso | Evento durable antes de liberar y privilegios append-only. SEC-024/032/034. | Operador privilegiado de BD y retención pendiente de aprobación. |
| A07 | Elevación y divulgación, F3/F5 | Soporte o usuario sin rol ve fixtures protegidos o auditoría | Grant excepcional, pesquisa con filtros y rol, evidencia de su propia lectura. SEC-020–023. | Reidentificación y alcance excesivo de filtros. |
| A08 | Denegación de servicio, F1/F4/F5 | Presión por solicitudes o indisponibilidad de dependencias críticas | Límites, fallo cerrado, presupuesto y escenarios de recuperación. SEC-019/024/025/035. | Saturación del host. Sin datos de rendimiento aún. |
| A09 | Divulgación, F1/F6 | Datos sensibles en el navegador o una salida operativa | CSP, texto seguro, TLS, DTO mínimo, logs separados y sanitizados. SEC-026 y comprobación de headers y logs. | Telemetría o diagnóstico en nuevas rutas. |
| A10 | Manipulación, cadena de build | Artefacto o dependencia alterada | Sumas del bootstrap, lock/BOM, SBOM, análisis local y revisión. | Vulnerabilidades transitivas o publicación de origen comprometida. |

La audiencia de la demo debe poder ver decisiones y resultados sin acceder a secretos o contenido real. Reabrir el modelo al agregar un proxy, una BD remota, IdP/KMS o un rol nuevo.
