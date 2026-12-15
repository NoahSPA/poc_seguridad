# GAP-LOG-SECRETS · Correlación y exclusión de datos sensibles

**VERIFICADO** para los escenarios muestreados. La prueba cubre el arranque, autenticación y consulta pública en Oracle y el fallo de auditoría durante una entrega reservada y una pesquisa en integración H2. V16 mantiene su referencia por capítulo.

| Comprobación | Resultado del 11 de diciembre de 2026 |
| --- | --- |
| `sec024WithholdsDocumentAndSearchResultsWhenAuditWriteIsUnavailable` | 19:03:59–19:04:13 UTC. Salida `0`, una prueba aprobada. Se entregó el fixture con `200`, se retiró temporalmente el permiso de escritura de la bitácora descartable y ambas rutas devolvieron `503` vacío. El permiso se restauró en `finally` y la entrega volvió a `200`. |
| Captura de logs de SEC-024 | Cada `503` tuvo una advertencia operativa con el `X-Request-ID` de la respuesta. La captura contiene cero coincidencias para contraseñas, semillas TOTP, KEK, identificadores de sesión y adjunto. Las aserciones de ausencia no imprimen los valores si fallan. |
| Aplicación y `audit-init` contra Oracle | 19:04:22–19:04:23 UTC. Salida `0`. Inicio fallido `401`, inicio con TOTP `204`, consulta `200`, logout `204` y sesión invalidada `401`. Cero coincidencias en 39 líneas de la aplicación para 18 valores de archivos sintéticos, contraseña inválida, identificador de sesión y código TOTP. El inicializador completó su ejecución con cero líneas. [Entorno Oracle y SHA-256 del JAR](../g1/ORACLE.md) |
| Salidas de los lanzadores | 19:07:23–19:07:24 UTC. La captura aislada confirmó el positivo anterior: Windows imprimía la semilla generada y Docker el código vigente. Tras el ajuste, cero coincidencias. Windows creó y reutilizó el archivo de semilla y conservó la opción de pasarla por entorno. Docker mostró el comando a demanda. |

## Reproducción y alcance

```powershell
mvn -B -ntp -f backend/pom.xml `
    '-Dtest=AuditIntegrationTest#sec024WithholdsDocumentAndSearchResultsWhenAuditWriteIsUnavailable' `
    test
```

La prueba ejecuta Spring y H2 reales en Windows x64, Temurin 21.0.13.1+2 y Maven 3.10.3. El test evaluado tiene SHA-256 `6aa11eb550e954c9d5592e1e6efe7470facd96760174ea2109ccb0a72b5cecd9`. Base Git `43c74b8dfd9f0c81fc44c44616fecc92356517bc` con cambios locales. La revisión Oracle usó Docker Desktop 29.7.2 y Node.js 24.24.0. Se compararon los marcadores con la salida estándar y de error de los dos contenedores en memoria. El informe conserva solo recuentos.

La prueba de PowerShell 7.7.0 ejecutó en aislamiento los bloques reales de aprovisionamiento y mensaje de cada lanzador. SHA-256 de `scripts/start.ps1` `bba3a84f6c1a494b2955426c8aa6b218834898cfc1f6ca4f8d3ebd5fc6c5887f`. SHA-256 de `docker/scripts/start.ps1` `fa269764075e9d2e4e8af0e917b405233cb0b437a7b7cc6e91c55cddc74a80d9`. La obtención explícita del código se hace en una sesión privada. [Guía de levantamiento](../../docs/operations/GUIA-RAPIDA.md)

La suite completa posterior se ejecutó con `mvn -B -ntp -o -f backend/pom.xml test` de 19:07:55 a 19:08:23 UTC. Salida `0`, 74 casos, 73 aprobados, cero fallos y errores, un benchmark omitido.

Quedan fuera de la muestra los colectores externos y la entrega reservada en Oracle. La revisión independiente sigue pendiente.
