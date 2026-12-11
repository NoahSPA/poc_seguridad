# G6 · Fallo cerrado y recuperación

El 10 de diciembre de 2026 a las 22:17 UTC, `.\scripts\start.ps1 -BuildOnly` terminó con código 0. Surefire informó **45 pruebas aprobadas, cero fallos y cero errores**. La única omisión fue el benchmark optativo de G7, ejecutado por separado en su corte. Se usó Windows 11, JDK 21.0.13.1+2, Spring Boot 4.0.10, Tomcat por HTTP de loopback y H2 2.4.240 con datos sintéticos.

- JAR `backend/target/unijud-poc-0.1.0-SNAPSHOT.jar`, SHA-256 `b2e88b85ee9110d51218b3c5fc16cd4a354015d09c5b677bb7956ecd8840c374`.
- `AuditIntegrationTest.java`, SHA-256 `fc464c3bb9a94610f9f3d4df3e7855c9138b2374ea9ef5da35856d0932a0f6f5`. El reporte Surefire `backend/target/surefire-reports/TEST-cl.unijud.poc.audit.AuditIntegrationTest.xml` contiene ambos casos aprobados.
- La revisión independiente cubrió el diseño de la inyección en el proveedor, la conservación de sesiones emitidas y el aislamiento de la tabla documental. La ejecución de la suite verificó el corte.

## Identidad local

La PoC autentica contra `InMemoryUserDetailsManager`. Una envoltura exclusiva de prueba delega al proveedor local en condiciones normales e inyecta `InternalAuthenticationServiceException` cuando se activa la falla. El cliente usa credenciales sintéticas correctas y un token CSRF vigente en una sesión previa anónima. La prueba ejecuta la cadena de seguridad real de Spring, desde el POST de login hasta el acceso HTTP a la descarga.

| Momento | Resultado verificado |
| --- | --- |
| Antes | Login `204` y descarga ordinaria `200`. |
| Durante | Login `401` vacío y sin cookie de reemplazo. El identificador anónimo previo recibe `401` tanto al consultar la sesión como al pedir el adjunto. La descarga queda sin cuerpo y sin cabecera de adjunto, con cero eventos `RELEASE_AUTHORIZED` para su solicitud. |
| Después | Al retirar la falla en `finally`, un nuevo login obtiene `204` y la descarga obtiene `200` con exactamente un evento durable `RELEASE_AUTHORIZED` correlacionado. |

La prueba también comprueba `204` al consultar la sesión que ya estaba autenticada. La indisponibilidad se verifica en el inicio de sesión, que es donde la PoC usa el proveedor. Una caída o revocación en un IdP externo queda fuera de este entorno. [Prueba](../../backend/src/test/java/cl/unijud/poc/audit/AuditIntegrationTest.java#L141)

## Almacén documental

La prueba vuelve temporalmente inaccesible la tabla `documento_reservado` mediante un renombrado reversible en H2 judicial aislado y la restaura en `finally`. Las sesiones, la política, las claves, el grant excepcional y el archivo de auditoría siguen operativos. Las llamadas ordinaria y excepcional usan desafíos recién firmados. La consulta protegida de estado sigue devolviendo `200`, lo que permite comprobar que la política de acceso continúa disponible.

| Momento | Resultado verificado |
| --- | --- |
| Antes | Descarga ordinaria y excepcional `200`. |
| Durante | Verificación del sobre y ambas descargas devuelven `503` vacío, con `no-store` y sin cabecera de adjunto. Por cada descarga se comprueba un evento durable `UNAVAILABLE` y cero `RELEASE_AUTHORIZED`, correlacionados por ID de solicitud. |
| Después | Verificación `204` y ambas descargas `200` con las mismas sesiones, desafíos nuevos y un evento durable de entrega por respuesta. |

[Prueba](../../backend/src/test/java/cl/unijud/poc/audit/AuditIntegrationTest.java#L168)

## Evidencia previa del gate

- SEC-019 mantiene el sobre intacto si la KEK queda indisponible. [Cifrado y fallo de KEK](../uc-03/SEC-017-019.md)
- SEC-024 bloquea la entrega y la pesquisa cuando la escritura obligatoria no se confirma. [Auditoría](../uc-07/SEC-022-024.md)
- SEC-035 bloquea la entrega cuando se pierden perfiles o el acceso a grants y recupera el servicio. [Permisos](../b08/SEC-035.md)
- SEC-034 recuperó el evento original y una delegación activa tras reiniciar el proceso de Compose con su volumen existente. [Reinicio](../docker/ARRANQUE.md)
