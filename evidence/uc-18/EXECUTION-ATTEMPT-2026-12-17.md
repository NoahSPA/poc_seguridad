# UC-18 — intento de ejecución Oracle

## Resultado

`ModeloCasosTest#altaYBajaDeUsuario` no pudo ejecutar el flujo de negocio. El contexto Spring llegó a inicializarse, pero Tomcat no pudo abrir su conexión loopback de prueba:

```text
java.net.SocketException: Permission denied: connect
Unable to establish loopback connection
```

La ejecución terminó con código 1 y el caso quedó `NO_EJECUTADO`; no se interpreta como aprobado ni como fallo funcional del alta/baja.

## Reproducción

```powershell
$taskJavaHome = (Resolve-Path '.tools/jdk-25.0.5.1+2').Path
$env:JAVA_HOME = $taskJavaHome
& '.tools/apache-maven-3.9.16/bin/mvn.cmd' -B -ntp -o -s '.tools/unijud-crypto-offline-settings.xml' `
  -f backend/pom.xml -Dtest=ModeloCasosTest#altaYBajaDeUsuario test
```

Entorno: Windows x64, Java 25.0.5.1+2, Maven 3.9.16, Spring Boot 4.0.10, perfil `oracle`.

Limitación: el sandbox impidió la conexión loopback requerida por el servidor embebido. No se modificó la prueba, el código de producción ni los datos Oracle.
