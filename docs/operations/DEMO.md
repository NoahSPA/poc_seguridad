# Guion de demostración de UNIJUD

Duración objetivo de 20 minutos. Usa identidades, causas y claves sintéticas. Prepara sesiones separadas para consulta, lectura civil, soporte, administración y auditoría. Arranca la PoC y comprueba el certificado local antes del ensayo. Configura una clave de posesión para cada identidad que descargará un adjunto, según el contrato de API. [Arranque](../../README.md) · [API y posesión](../api/INVENTARIO.md)

| Minutos | Acción | Evidencia esperada |
| --- | --- | --- |
| 0–3 | UC-01. Crea una causa pública sintética con `ingresador-demo` y consúltala con `consulta-demo`. `C-100-2026` pertenece a evidencia histórica y no se siembra en el runtime actual. | Cuatro campos públicos. Una petición anónima a la API recibe 401. |
| 3–6 | UC-02. Pide C-310-2026 desde consulta y luego desde lectura civil. | Denegación inicial y acceso autorizado para el lector del tribunal. |
| 6–9 | UC-03. Verifica el sobre, solicita un desafío nuevo y firma la descarga. Correlaciona la respuesta con la bitácora. | Descarga sintética y evento durable. Muestra la evidencia de ciphertext con acceso segregado. |
| 9–13 | UC-04. En soporte muestra la simulación y la denegación del adjunto. Desde administración concede el grant con ticket y motivo sintéticos. Descarga con soporte y revoca. | Denegación, entrega auditada con grant vigente y nueva denegación después de revocarlo. |
| 13–16 | UC-05 y UC-06. Concede por causa un grant temporal a consulta, usa la sesión existente, revoca y cierra sesión. | Acceso durante la vigencia, revocación efectiva y 401 después de logout. Usa un desafío nuevo en cada descarga. |
| 16–18 | UC-07. Pesquisa como auditor por usuario, ventana UTC e ID de solicitud. | Evento correlacionado y registro de la propia pesquisa. |
| 18–20 | Presenta el cierre seguro y las mediciones ya registradas. | Medición HTTPS con 1 MiB en el entorno evaluado. |

Para registrar el ensayo, anota fecha UTC, versión o SHA-256, operador, duración y resultados por paso. Conserva estados e IDs de solicitud y omite cookies, claves y cuerpos reservados. El recorrido completo con otro operador sobre el artefacto final sigue pendiente. [Casos funcionales](../../evidence/g4/SEC-006-030.md) · [Resiliencia](../../evidence/g6/RESILIENCIA.md) · [Rendimiento](../../evidence/g7/PERFORMANCE-REPORT.md)
