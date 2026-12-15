# G1 · Build y arranque reproducibles

**VERIFICADO** para el corte de Windows x64 con H2. Dos instalaciones limpias produjeron el mismo JAR. La copia con el lanzador corregido sirvió Angular y completó UC-01 por HTTPS. El corte posterior usa Oracle tanto en Windows como en Docker y tiene pendiente su propia verificación limpia y el arranque E2E. [Guía vigente](../../docs/operations/GUIA-RAPIDA.md) · [ADR-009](../../docs/architecture/ADR-009-oracle-runtime.md)

## Alcance

La evaluación del 11 de diciembre de 2026 usó Windows 11 x64 (build 26200), PowerShell 7.7.0, Node.js 24.24.0, npm 11.21.3, Temurin 21.0.13.1+2 y Maven 3.10.3. Las copias de prueba contienen el código de aplicación del commit `43c74b8dfd9f0c81fc44c44616fecc92356517bc`, árbol `2c67db285940ee29bcce327c02acf1059fd5cfa6`. La segunda copia incorpora el ajuste de `scripts/start.ps1`, con SHA-256 `99e24f94d68facf47b33b1fcdaf43a992c2879c0f9b4dede62c02f01edb46809`. El trabajo concurrente de MFA quedó fuera de estas copias.

`scripts/bootstrap.ps1` fija las versiones y verifica los archivos de las herramientas mediante SHA-256 o SHA-512. `frontend/package-lock.json` fija las dependencias npm con integridad. `backend/pom.xml` fija el BOM de Spring Boot 4.0.10, Flyway 13.13.0 y las versiones explícitas de los plugins y dependencias que sobreescribe. El perfil `h2` usa H2 2.4.240. [Inventario técnico](../../docs/discovery/TECHNOLOGY-INVENTORY.md)

## Ejecución

El primer intento, a las 13:24:07 UTC, salió con código `1` porque el entorno restringido no resolvió `nodejs.org`. Los reintentos usaron dos exportaciones separadas de `git archive`, ambas sin `.tools`, `.poc`, `frontend/node_modules`, `frontend/dist` ni `backend/target` al inicio. Tuvieron acceso a los registros oficiales de herramientas y dependencias.

| Build limpio | Intervalo UTC | Salida | Surefire |
| --- | --- | ---: | --- |
| Lanzador original | 13:24:46–13:41:28 | `0` | 55 casos, 54 aprobados, 0 fallos, 0 errores y 1 omitido. |
| Lanzador con H2 por defecto | 13:26:50–13:42:17 | `0` | 55 casos, 54 aprobados, 0 fallos, 0 errores y 1 omitido. |

Cada build ejecutó `scripts/start.ps1 -BuildOnly`, que llama a `npm ci`, `npm run build` y `mvn -B -ntp -f backend/pom.xml clean verify` con la caché de esa copia. Ambos JAR `unijud-poc-0.1.0-SNAPSHOT.jar` dieron el SHA-256 `559d53b44cef9950b2e6adaf91e78f211ce5e4e0416ea685b9068ae05bc0a893`. La omisión corresponde a `AuditIntegrationTest#measuresPublicAndDelegatedContentOverHttps`, condicionado a `UNIJUD_B08_RESULTS`.

Se intentó un build adicional con copias de cachés y modo offline dentro del sandbox, como alternativa al fallo de DNS. Compiló Angular y Java, pero Maven salió con código `1`. Surefire registró 49 errores de inicialización en las clases de integración a partir de `Permission denied: connect` en loopback. Los dos builds limpios pudieron ejecutar esas conexiones con el acceso autorizado.

La guía de Windows de ese corte documentaba H2, pero el JAR seleccionaba Oracle cuando el proceso no definía `SPRING_PROFILES_ACTIVE`. El ajuste del corte evaluado seleccionó `h2` en el lanzador si esa variable estaba vacía, conservó perfiles explícitos y restauró el valor al salir. `docker compose -f docker/compose/compose.yaml config --quiet` salió con código `0` con Compose v5.5.0 y valores sintéticos para la interpolación.

## Arranque y UC-01

La comprobación ejecutó el bloque de arranque de cada lanzador después de `-BuildOnly` sobre su JAR ya empaquetado. El cliente Node confió en el PEM generado para esa ejecución. Se usaron datos sintéticos y puertos de loopback aislados. El SHA-256 del JAR se comprobó antes y después del arranque.

| Comprobación | Resultado |
| --- | --- |
| Lanzador corregido, 13:42:34–13:42:43 UTC | Perfil `h2` sin configuración explícita. Tomcat HTTPS en `127.0.0.1:19445`, TLS 1.3 y cinco migraciones Flyway aplicadas. La comprobación terminó con salida `0`. |
| Angular en el JAR | `200` en `/`, `/main.js` y `/styles.css`. El HTML incluyó el elemento raíz Angular y las cabeceras CSP y HSTS. |
| UC-01 y sesión | `401` anónimo. Login con CSRF `204`, con renovación de la cookie `Secure`, `HttpOnly`, `SameSite=Strict` y `Path=/`. La sesión autenticada recibió `200` para `C-100-2026`, con exactamente `rit`, `tipoProcedimiento`, `tribunal` y `estado`. |
| UC-01 y logout | `400` para `INVALIDO`, `404` para `C-999-2026` y `401` al reutilizar la sesión cerrada. Esas respuestas llegaron con cuerpo vacío. El logout devolvió `204`. |
| Lanzador original, 13:42:44–13:42:51 UTC | Seleccionó `oracle` sin perfil explícito. El destino JDBC se fijó en un puerto de loopback sin servicio para aislar la prueba. El JAR salió con código `1` al inicializar la conexión. |

La revisión independiente y la aceptación del equipo quedan pendientes.

## Reproducción

Para reproducir el corte H2, exporta el commit indicado y aplica el ajuste del perfil al bloque de arranque del lanzador. Desde esa copia limpia, ejecuta en PowerShell 7.4 o superior:

```powershell
.\scripts\start.ps1 -BuildOnly
Get-FileHash -Algorithm SHA256 backend/target/unijud-poc-0.1.0-SNAPSHOT.jar
```

Repite en otra copia sin herramientas ni cachés en `.tools/`. Surefire conserva sus reportes en `backend/target/surefire-reports/`.

En la misma copia, ejecuta `.\scripts\start.ps1` sin definir `SPRING_PROFILES_ACTIVE` en la consola de prueba. El script solicita la clave sintética y muestra el PEM de la ejecución. Abre la aplicación en el origen local indicado, verifica el certificado contra ese PEM e inicia sesión como `consulta-demo`. Para comprobar la API con un cliente HTTPS, usa el PEM como CA para esa conexión. [Inventario HTTP](../../docs/api/INVENTARIO.md)
