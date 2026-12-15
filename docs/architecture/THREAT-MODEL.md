# Modelo inicial de amenazas STRIDE

Alcance de la PoC del concurso y sus siete casos de uso. Usar los [flujos F1–F6](DATA-FLOW.md) para identificar fronteras. Activos principales: credenciales y sesiones, metadatos y contenido reservado, grants, KEK/DEK, eventos forenses y artefactos de build. La [matriz](../security/ASVS-MATRIX.md) conserva cobertura y estado de evidencia. Las pruebas son locales y de regresión de controles.

| ID | STRIDE y frontera | Amenaza | Control y verificación prevista | Riesgo residual |
| --- | --- | --- | --- | --- |
| A01 | Suplantación, F1/F2 | Acceso con sesión ausente, vencida o de otro ciclo | Sesión opaca, renovación, cookie restringida, cierre servidor y TOTP en el login. SEC-001/002/013 y expiración. | Compromiso del navegador, secreto TOTP compartido y ausencia de IdP. |
| A02 | Manipulación, F1 | Operaciones inválidas o no autorizadas iniciadas desde el navegador | CSRF, método HTTP, DTO mínimo, validación y desafío de posesión para sensibles. SEC-014/015/016/027. | Acciones en origen por un navegador comprometido. |
| A03 | Elevación y divulgación, F1/F3 | Acceso a causa, documento o función de otro ámbito | PEP/PDP por objeto y función, DTO mínimo, denegación segura. SEC-003–007/028/030. | Política incorrecta o clasificación defectuosa de datos fuente. |
| A04 | Elevación, F3 | Grant vigente fuera de alcance, persistencia tras revocación o auto-otorgamiento | Alcance, autoridad actual, TTL, revocación y evento atómico. SEC-008–012/029/031. | Solicitudes en vuelo y pérdida concurrente de autoridad. |
| A05 | Divulgación y manipulación, F3/F4 | Lectura de reservado desde BD o liberación de contenido con integridad inválida | AES-GCM envelope y KEK fuera de BD. SEC-017–019/033. | Control total del proceso o del proveedor de claves. |
| A06 | Repudio, F5 | Pérdida o alteración de la evidencia de acceso | Evento durable antes de liberar y privilegios append-only. SEC-024/032/034. | Operador privilegiado de BD y retención pendiente de aprobación. |
| A07 | Elevación y divulgación, F3/F5 | Soporte o usuario sin rol ve fixtures protegidos o auditoría | Grant excepcional, pesquisa con filtros y rol, evidencia de su propia lectura. SEC-020–023. | Reidentificación y alcance excesivo de filtros. |
| A08 | Denegación de servicio, F1/F4/F5 | Presión por solicitudes o indisponibilidad de dependencias críticas | Límites, fallo cerrado, presupuesto y escenarios de recuperación. SEC-019/024/025/035. | Saturación del host. G7 midió 1 y 10 sesiones; 25 y 50 siguen sin medir. |
| A09 | Divulgación, F1/F6 | Datos sensibles en el navegador o una salida operativa | CSP, texto seguro, TLS, DTO mínimo, logs separados y sanitizados. SEC-026 y comprobación de headers y logs. | Telemetría o diagnóstico en nuevas rutas. |
| A10 | Manipulación, cadena de build | Artefacto o dependencia alterada | Sumas del bootstrap, lock/BOM, SBOM, análisis local y revisión. | Vulnerabilidades transitivas o publicación de origen comprometida. |

La audiencia de la demo debe poder ver decisiones y resultados sin acceder a secretos o contenido real. Reabrir el modelo al agregar un proxy, una BD remota, IdP/KMS o un rol nuevo.

## Colocación en la matriz del observatorio

La cuadrícula 5×5 no mide frecuencia de ataque ni daño institucional. Coloca cada amenaza con dos lecturas del catálogo.

El impacto sale del activo: 5 para causa reservada, contenido reservado y grant; 4 para sesión, bitácora, fixture con bitácora, DTO o logs, y build; 3 para la solicitud y para la disponibilidad del control.

La probabilidad sale de los controles ligados a la amenaza, en cualquiera de los dos sentidos del catálogo, y de sus pruebas, en este orden: 5 si hay vulnerabilidad confirmada o una prueba fallida; 4 si una prueba no está verificada, falta, o el control no tiene pruebas; 3 si las pruebas están verificadas y algún control sigue abierto; 2 si controles y pruebas están verificados y queda el residual; 1 si, además, el corte marca la amenaza como mitigada.

La banda es el producto: 1 a 4 bajo, 5 a 9 medio, 10 a 15 alto, 16 a 25 crítico. Un activo nuevo sin fila en esta regla deja la regeneración en error, para no inventar un número.
