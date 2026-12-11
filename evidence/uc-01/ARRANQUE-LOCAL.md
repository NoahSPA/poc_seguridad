# Evidencia del arranque local de UC-01

Verificado el 10 de diciembre de 2026 entre las 14:57 y las 14:58 UTC en Windows x64 con PowerShell 7.6.9, Node.js 24.24.0, npm 11.21.3, Temurin 21.0.13.1+2, Maven 3.9.12 y Chrome 157.0.8103.79. El entorno de trabajo carece de metadatos Git. El SHA-256 del JAR evaluado es `99b265fcaf05ed7ad2afc47faebf7f76fe30bacff7e38c695b0add77531b0c10`. El SHA-256 del archivo de bloqueo es `2a7e22b89176431376fb1582fb8f0b5d66292173a8733afcdae964ea35412aa0`.

| Verificación | Resultado observado |
| --- | --- |
| `.\scripts\start.ps1` | Compiló Angular 22.3.0, empaquetó la pantalla en el JAR e inició Spring Boot 4.0.10 en `127.0.0.1:8443` por HTTPS. Flyway aplicó la migración `V1`. |
| Integración Maven con Tomcat y H2 reales en puerto local aleatorio | Cuatro pruebas aprobadas, cero fallos u omisiones. El reporte se genera en `backend/target/surefire-reports/cl.unijud.poc.PublicCaseIntegrationTest.txt`. |
| Solicitudes TLS a `https://127.0.0.1:8443` con el PEM de la ejecución | `200` para HTML, JavaScript y CSS, con CSP y HSTS en la respuesta de la página. API con `200` y campos públicos para `C-100-2026`, `404` para `C-999-2026`, `400` para `INVALIDO` y `401` para la ruta sin inventariar `/api/v1/causas`. |
| Chrome headless con el certificado local fijado a su clave pública | El formulario mostró el resultado de `c-100-2026`, el mensaje de ausencia para `C-999-2026` y la validación para `mal-formato`. La ejecución no registró excepciones de JavaScript. |

Para reproducir el flujo, sigue el [arranque documentado](../../README.md) y prueba los tres RIT indicados en el formulario o la API. El alcance cubre el arranque y la consulta de fixtures públicos. La prueba con sesión SEC-002 sigue pendiente.

Flyway advirtió que H2 2.4.240 supera su versión verificada. En este corte se comprobó que la migración y las consultas funcionan con la combinación fijada por Spring Boot. La compatibilidad de futuras migraciones queda por verificar.
