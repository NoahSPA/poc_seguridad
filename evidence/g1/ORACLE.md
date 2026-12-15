# G1 · Build reproducible y arranque Oracle

**VERIFICADO** para el build del JAR y UC-01 por HTTPS con un PDB Oracle 19c nuevo en la CDB local de la PoC.

## Build desde dos instalaciones limpias

El 11 de diciembre de 2026 se congelaron los archivos de `backend/`, `frontend/`, `scripts/` y `docker/` de la copia de trabajo. Base Git `43c74b8dfd9f0c81fc44c44616fecc92356517bc`, con cambios locales. El [manifiesto de 102 archivos](oracle-source-files.sha256) tiene SHA-256 `63c7fbc0f8f7e7e84a35ceed825d90b14d5a07fe3006afb72eedc32e485c4494`.

Se crearon dos copias sin `.tools/`, `.poc/`, `frontend/node_modules/`, `frontend/.angular/`, `frontend/dist/` ni `backend/target/`. Cada una descargó y verificó sus herramientas e inició cachés npm y Maven propias. Entorno Windows 11 x64 (build 26200), PowerShell 7.7.0, Node.js 24.24.0, npm 11.21.3, Temurin 21.0.13.1+2 y Maven 3.10.3.

```powershell
.\scripts\start.ps1 -BuildOnly
Get-FileHash -Algorithm SHA256 backend/target/unijud-poc-0.1.0-SNAPSHOT.jar
```

| Copia | Inicio UTC | Fin UTC | Salida | Suite Surefire |
| --- | --- | --- | --- | --- |
| A | 18:42:17 | 18:52:54 | `0` | 74 casos, 73 aprobados, 0 fallos, 0 errores y 1 omitido. |
| B | 18:42:17 | 18:52:58 | `0` | 74 casos, 73 aprobados, 0 fallos, 0 errores y 1 omitido. |

En ambas copias se omitió el benchmark que requiere `UNIJUD_B08_RESULTS`. Los dos JAR dieron SHA-256 `3aa57c2c953804f629abd6471ae7cc3a559a5f460cfadb13734efe3c798b332b`. Su contenido incluye Angular, `application-oracle.yaml`, `ojdbc11-23.9.0.25.07.jar` y `flyway-database-oracle-13.13.0.jar`. H2 se usó en Surefire, con alcance `test` y fuera del JAR.

## Arranque local sobre Oracle

- A las 18:43:21 UTC se inició una CDB Oracle 19c nueva sin puerto publicado. `docker compose up --wait --wait-timeout 900 oracle` salió con código `1` por espera agotada durante DBCA. La inicialización quedó en 36 % dentro de esa ventana. Se detuvo ese contenedor y se conservó su volumen de prueba.
- Entre 19:00:10 y 19:00:16 UTC se creó `UNIJUDG1` desde el seed de la CDB local `poc-oracle19c`, con archivos propios y cuatro cuentas nuevas. Se usó un puente de prueba para acceso al PDB. El PDB `UNIJUDPDB` existente quedó fuera de la prueba. Oracle 19c se ejecutó con el digest `sha256:2df7530ac81566f8659e13d41fda029e5c08a983147e5b372b173476a74ab62e`. [Creación de PDB desde el seed](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/CREATE-PLUGGABLE-DATABASE.html)
- El primer `audit-init` salió con `1` y `ORA-01031` al ejecutar `CREATE SYNONYM`. Se añadió ese permiso a `AUDIT_WRITER` y `AUDIT_READER` en su propio esquema. Los `GRANT` de acceso a las tablas se conservaron. Se aplicaron las mismas dos concesiones al PDB aislado y `audit-init` salió con `0`. El script entregado `docker/oracle/setup/01_poc_users.sh` tiene SHA-256 `cbd4f46f962ea2baef473f8387aa31b484f79271f716d12833d7805a571d0f7f`. [Privilegios de sinónimos privados](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/CREATE-SYNONYM.html)
- En Docker Desktop 29.7.2 Linux amd64 y Compose v5.5.0 se montaron en solo lectura el JAR A y el entrypoint del corte. Se usó la imagen local con ID `sha256:eb6cd7d681b210a532cdc296bc9994c2ddb62b490d4b0fa36e3b6e67ddee8bd8`, usuario `10001:10001`, perfil `oracle` y las restricciones de Compose. Se ejecutó `docker compose up --no-build --no-deps --exit-code-from audit-init audit-init` y luego `docker compose up -d --no-build --no-deps --wait app` con las superposiciones del entorno de prueba. El montaje evitó una tercera compilación del JAR para el contenedor.
- `app` inició a las 19:01:27 UTC. Flyway aplicó cinco migraciones hasta `v5` en `UNIJUD_APP`. `sha256sum /app/app.jar` coincidió con A y B. El proceso cargó `jdbc:oracle:thin:@//ora-pdb-g1:1521/UNIJUDG1` y el estado de salud respondió en `127.0.0.1:19447`.

## UC-01 por HTTPS

Entre 19:02:39 y 19:02:40 UTC, un cliente Node.js confió en el PEM exportado del contenedor y negoció TLS 1.3. El HTML incluyó la raíz Angular, CSP y HSTS. Se comprobó la renovación de `__Host-UNIJUD` y sus atributos `Secure`, `HttpOnly`, `SameSite=Strict`, `Path=/` y alcance de host.

| Solicitud | Resultado |
| --- | --- |
| `/`, `/main.js`, `/styles.css` | `200` |
| Consulta anónima | `401` vacío |
| Inicio solo con contraseña | `401` vacío |
| Inicio con contraseña, TOTP y CSRF | `204` vacío |
| `C-100-2026` y `O-200-2026` con sesión | `200` con cuatro campos públicos. Comparación exacta del DTO civil y verificación de campos en el DTO laboral. |
| RIT mal formado o inexistente | `400` y `404`, ambos vacíos |
| Cierre con CSRF y consulta posterior con la cookie anterior | `204` y `401`, ambos vacíos |

Para reproducir el arranque, usa el JAR de una de las copias limpias, el perfil `oracle`, cuentas sintéticas en un PDB aislado y el PEM de esa ejecución. Aplica el script de usuarios antes de `audit-init`. En un PDB PoC ya provisionado que tenga el error `ORA-01031`, aplica las dos líneas `GRANT CONNECT, CREATE SYNONYM` dentro del PDB correspondiente. La prueba cubre HTTP real desde el cliente hasta Oracle, con los estáticos del JAR. El recorrido de navegador y la creación de una CDB nueva en Compose quedan fuera del resultado aprobado. La revisión independiente queda pendiente. [Guía vigente](../../docs/operations/GUIA-RAPIDA.md)
