# Cortes verticales y Java 25

**IMPLEMENTADO** el 14 de diciembre de 2026. La suite y el build del front terminaron con salida 0. No hay revisión independiente. La imagen Docker no se reconstruyó, así que G5 de la imagen anterior no cubre este JDK.

## Entorno

Windows x64. Temurin `25.0.5.1` (`JAVA_HOME` en `.tools/jdk-25.0.5.1+2`). Maven `3.10.3`. Node.js `24.24.0`. Spring Boot `4.0.10`. Angular `22.3.0` con `@angular/router` `22.3.0`. Perfil de pruebas `h2`.

HEAD `43c74b8dfd9f0c81fc44c44616fecc92356517bc`. Árbol de ese commit `2c67db285940ee29bcce327c02acf1059fd5cfa6`. El corte evaluado está en el árbol de trabajo, sin commit.

## Backend

Comando, desde la raíz:

```powershell
$env:JAVA_HOME = (Resolve-Path '.tools/jdk-25.0.5.1+2').Path
$env:Path = "$env:JAVA_HOME\bin;" + $env:Path
& '.tools/apache-maven-3.10.3/bin/mvn.cmd' -B -ntp -f backend/pom.xml test
```

Inicio de la prueba de integración a las 12:59:52 UTC-3. Fin `2026-12-14T13:00:52-03:00` (`2026-12-14T16:00:52Z`). Salida 0. Surefire: 88 pruebas, 0 fallos, 0 errores, 1 omitida. La omitida es `AuditIntegrationTest#measuresPublicAndDelegatedContentOverHttps` porque no existe `UNIJUD_B08_RESULTS`. `ModuleBoundariesTest` ejecutó 15 reglas, 0 fallos, sobre los paquetes `features` y `shareds`.

## Front

`npm run build` en `frontend/`, con el Node de `.tools`, terminó a las `2026-12-14T15:58:12.882Z`. Salida `frontend/dist/unijud`. Maven copió 19 archivos de `frontend/dist/unijud/browser` al classpath estático en la corrida de las 13:00.

La pantalla de inicio de sesión, la consulta pública, la denegación de una causa reservada y el cierre de sesión no se recorrieron en el navegador: en esta corrida no había un proceso escuchando en `127.0.0.1:8443`.

## Residual

Las bases de la imagen quedaron fijadas a Temurin `25.0.5.1+2` por digest. El pin `libc6=2.39-0ubuntu8.13` no se volvió a comprobar contra esas bases. No se afirma que el contenedor arranque.
