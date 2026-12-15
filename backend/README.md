# Backend UNIJUD

Spring Boot sirve la API judicial con sesión, autorización, cifrado y auditoría en `backend/`. El JAR incluye la pantalla Angular para su origen HTTPS integrado. El runtime usa Oracle 19c en el perfil `oracle`.

Desde la raíz, prepara Oracle, esquemas y credenciales sintéticas según la [Guía Rápida](../docs/operations/GUIA-RAPIDA.md#6-backend-independiente). Para Local se requiere Windows x64 y PowerShell 7.4+. El bootstrap prepara Java 25, Maven 3.10.3 y Node 24.24.0.

```powershell
.\scripts\start.ps1 -BuildOnly
.\backend\start.ps1 -Mode Local
.\status.ps1 -Mode Local -Component Backend
.\stop.ps1 -Mode Local -Component Backend
```

`-BuildOnly` compila Angular en una carpeta temporal bajo `.poc/` y ejecuta Maven `clean verify`. Puedes mantener abierto el servidor de desarrollo Angular mientras se prepara el JAR. Para Docker, configura `ORACLE_19C_IMAGE` y usa `.\backend\start.ps1 -Mode Docker` desde la raíz. Cambia el modo en los comandos de ciclo de vida. Abre `https://127.0.0.1:8443/`. Los logs quedan en la consola y `.poc/runtime/` en Local. En Docker, desde la raíz, usa `docker --context desktop-linux logs unijud-app`. Si falla el inicio, verifica el listener, las credenciales JDBC y la inicialización de auditoría.
