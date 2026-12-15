# Validación de operabilidad

Ejecución del 14 de diciembre de 2026 desde las 17:28 UTC. Windows x64 10.0.26200, PowerShell 7.7.0, Docker Engine 29.7.2, Compose 5.5.0, Node 24.24.0 con npm 11.21.3, Temurin 25.0.5.1+2 y Maven 3.10.3. Base Git `43c74b8dfd9f0c81fc44c44616fecc92356517bc` con cambios de trabajo. JAR verificado en Windows, SHA-256 `1e5886914a9b24c8462eca3233ba094c2e9c3e306612ee3c30d549d2e02e4741`.

Usé puertos alternativos para evitar el servidor Angular y el Oracle de depuración ya presentes. Los ensayos Local se ejecutaron desde la raíz de una copia en `.poc/run validation`. Los Docker se ejecutaron en la raíz del checkout. Última repetición a las 18:01 UTC. Las pruebas de arranque verifican servicio disponible y ciclo de vida. Las suites de construcción conservan su alcance de prueba.

| Caso | Comando o preparación | Esperado | Resultado observado | Estado |
|---|---|---|---|---|
| RUN-01 | `.\backend\start.ps1 -Mode Local -SkipBuild` | JAR HTTPS con Oracle y auditoría. Sin procesos de los portales | HTTPS 18444, PID 27820. Frontend y Observatory detenidos. Oracle 19c en 11521 era una dependencia externa ya aprovisionada por RUN-04 | PASSED |
| RUN-02 | `$env:UNIJUD_FRONTEND_PORT='14200'; .\frontend\start.ps1 -Mode Local` | Angular HTTPS sin backend | HTTPS 14200 disponible, PID 37968. El estado indicó Backend detenido | PASSED |
| RUN-03 | `$env:OBSERVATORY_PORT='14173'; .\observatory\start.ps1 -Mode Local` | El observatorio responde sin app ni Angular | Observatorio HTTP 14173 disponible, PID 41744. Estado posterior a parada de Angular confirmó disponibilidad independiente | PASSED |
| RUN-04 | `$env:UNIJUD_ORACLE_PORT='11521'; $env:UNIJUD_PORT='18443'; .\backend\start.ps1 -Mode Docker` con imagen autorizada | Oracle sano, auditoría 0, app HTTPS, portales detenidos | Creación inicial de UNIJUDPDB en volumen de prueba. Oracle y app Healthy, auditoría completada y HTTPS 18443 disponible, con los dos portales detenidos | PASSED |
| RUN-05 | `$env:UNIJUD_FRONTEND_PORT='24200'; .\frontend\start.ps1 -Mode Docker` | Frontend sano sin arrancar Oracle ni backend | `unijud-poc-frontend-1 Healthy`, HTTPS 24200 | PASSED |
| RUN-06 | `$env:OBSERVATORY_PORT='24173'; .\observatory\start.ps1 -Mode Docker` | Observatorio sano sin arrancar backend | `unijud-poc-observatory-1 Healthy`, HTTP 24173. Se repitió con backend, frontend y Oracle detenidos | PASSED |
| RUN-07 | `.\start.ps1 -Mode Docker` | Oracle sano, auditoría 0 y los tres componentes disponibles simultáneamente | HTTP/HTTPS 18443, 24200 y 24173 disponibles. Oracle Healthy, audit-init código 0 y /api/v1/csrf 200 JSON a través del proxy Angular. Repetido desde los contenedores detenidos con -SkipBuild | PASSED |
| RUN-08 | `.\start.ps1 -Mode Local -SkipBuild` | Tres procesos en consolas distintas y respuestas HTTPS/HTTP | PIDs 21928, 37504 y 37956 registrados y activos. HTTPS 18444 y 14200, HTTP 14173, proxy 200 JSON. El modo Local usó Oracle ya disponible y dejó los tres procesos detenidos al finalizar | PASSED |
| RUN-09 | `.\frontend\start.ps1 -Mode Docker`, `.\frontend\start.ps1 -Mode Local`, `.\start.ps1 -Help` | Parámetros explícitos, sin preguntas de arranque | Angular respondió en ambos modos. Help devolvió sintaxis y componentes. Sin argumentos, se ingresó N y el lanzador tomó la rama Local, que detectó el puerto 14222 ocupado | PASSED |
| RUN-10 | Temporalmente `$env:Path=''`; `.\start.ps1 -Mode Docker -Component Observatory` | Detectar cliente faltante antes de arrancar | «Instala Docker Desktop con motor Linux y Compose» | PASSED |
| RUN-11 | Listener sintético exclusivo en loopback 14200; `.\start.ps1 -Mode Local -Component Frontend` | Rechazar el puerto ocupado y conservar su dueño | «El puerto 127.0.0.1:14200 está ocupado o reservado» | PASSED |
| RUN-12 | `.\stop.ps1 -Mode Local -Component Frontend` y `.\status.ps1 -Mode Local -Component Observatory`. Repetición con Docker | Angular se detiene y el observatorio sigue disponible | Observatorio Local PID 41744 disponible tras parar Frontend. Docker continuó `running healthy` | PASSED |
| RUN-13 | `.\restart.ps1 -Mode Local -Component Observatory -SkipBuild` | Nuevo proceso con el mismo endpoint | Paró PID 41744 y HTTP 14173 volvió con PID 34612. En Docker, observatorio detenido y reiniciado por separado, con los demás servicios todavía sanos | PASSED |
| RUN-14 | Lanzadores desde `.poc/run validation` | Rutas con espacios, dependencias y salida resueltas | Angular, observatorio y Maven `clean verify` ejecutados desde esa ruta | PASSED |
| RUN-15 | PowerShell parser, `docker compose ... config --quiet`, scripts y comandos indicados en la guía | Sintaxis y pasos reproducibles | 13 scripts parseados. Los dos archivos Compose pasan la evaluación en conjunto y el Compose de portales también valida por separado. La guía y el catálogo se contrastaron con los arranques documentados en esta matriz | PASSED |
| RUN-16 | `rg -n 'proxy.conf.json\|poc-oracle19c-compose' README.md docs docker observatory/data scripts .github` | Ausencia de rutas retiradas en contratos activos | Sin coincidencias. Los manifiestos históricos de evidencia conservan rutas de sus cortes originales | PASSED |
| RUN-17 | `SPRING_DATASOURCE_URL` con listener sintético ausente en 11522; `.\start.ps1 -Mode Local -Component Backend` | Identificar Oracle antes de abrir consola | «Oracle aislado no disponible en 127.0.0.1:11522» | PASSED |
| RUN-18 | `OBSERVATORY_EVIDENCE_DIR` hacia una ruta ausente; `.\observatory\start.ps1 -Mode Local`. GET `/data.js` | Portal disponible. Índices ausentes y G5 sin evaluación | HTTP 14173, G5 NO EVALUADO en validación y ambos índices `null` en el snapshot servido. La imagen del observatorio también arrancó sin índices externos | PASSED |

## Build y diagnóstico

- Windows, desde la raíz de la copia de prueba, `.\scripts\start.ps1 -BuildOnly` produjo el JAR y Maven informó 88 pruebas, cero fallos, cero errores y una omitida.
- Desde `observatory/`, `node scripts/validate.mjs`, `node --test tests/rules.test.mjs` y `npm test` terminaron con salida 0. La suite tiene tres archivos de prueba. G3 sigue FALLIDO en la evaluación del catálogo. SEC-036 y SEC-037 aparecen como IMPLEMENTADO.
- Se corrigieron una dependencia de curl ausente en la imagen previa y la lectura obligatoria de índices externos del observatorio. El primer intento en el checkout principal encontró un binario de Node en uso. Las pruebas de instalación y ejecución Local de Angular se repitieron en una copia con su propio `node_modules`.
- La revisión independiente identificó herencia de secretos a portales, alcance de la excepción TLS del proxy, marcador de salud tras Ctrl+C y requisitos de reinicio. Se acotó el entorno de los portales, se restringió la excepción del proxy al origen autofirmado de desarrollo y se limpió el marcador. Se documentó la preparación del build cuando Angular tiene archivos en uso y el efecto de una configuración incorrecta en reinicio.

## Cambios de ejecución

- La raíz expone inicio, parada, reinicio y estado. Cada componente delega en el mismo flujo. Local registra el PID y su hora de inicio para acotar la parada y conserva transcripciones separadas.
- Compose conserva la secuencia Oracle, auditoría y backend, y añade un archivo para Angular y observatorio independientes. El JAR sigue sirviendo la pantalla integrada en su origen HTTPS.
- El proxy Angular admite un origen HTTPS configurable. El observatorio sigue disponible si faltan índices locales y señala la ausencia en la vista y en la evaluación de G5.
- La Guía Rápida, los README y Levantamiento del observatorio comparten los comandos y puertos de este corte. El manifiesto [OPERABILIDAD.sha256](OPERABILIDAD.sha256) identifica los archivos operativos revisados.
- El build instala curl para el health check TLS y mantiene la comprobación SHA-512 de Maven, las versiones fijadas de glibc y las imágenes base fijadas por digest. El análisis de suministro de este nuevo conjunto queda pendiente. Los informes históricos conservan su alcance y sus huellas.

## Prueba de consulta con Oracle

A las 18:00 UTC, desde PowerShell, `Invoke-RestMethod` y `Invoke-WebRequest` ejercitaron la ruta `https://127.0.0.1:24200/api/v1/` a través del frontend Docker. Se obtuvieron CSRF 200, login sintético con TOTP 204, consulta de `C-100-2026` 200 con el RIT esperado y cierre de sesión 204. La prueba usó la excepción de cliente exclusivamente para el certificado autofirmado de esta URL loopback. Se registraron solo los códigos y el RIT sintético.

La repetición Docker desde los contenedores detenidos reutilizó las siguientes imágenes. Después de las pruebas, `.\stop.ps1 -Mode Docker` detuvo los contenedores de la PoC. `docker volume ls` confirmó que el volumen `unijud-poc_oracle_data` permaneció.

| Imagen | SHA-256 |
|---|---|
| Backend | `12405d3d2fdce60ffd93640ce19adcea0cf57fca8c7ad3e6c78fc85228316bdc` |
| Frontend | `2f2d790e8babcc580c2eae277f97e37f37840a8d398c36e9ab04f1e03db19dad` |
| Observatorio | `7415b27d42e66f6b24e30f0b556febbe9d3d5a98860c86aabffca6f50d220d6e` |

A las 18:04 UTC se repitió el ciclo con el margen de cierre de Oracle de 120 segundos. El primer cierre con el margen predeterminado había devuelto 137. Tras el ajuste, el log registró `ORACLE instance shut down` e `Instance shutdown complete`. El listener cerró correctamente. La parada conservó el volumen y el Oracle de depuración preexistente.

## Revalidación del 14/12/2026. Bloqueo de esbuild

- Windows x64, PowerShell 7.7, Node 24.24.0, Maven 3.10.3 y Java 25. Árbol de trabajo sobre 43c74b8dfd9f0c81fc44c44616fecc92356517bc. SHA-256 del JAR probado 60FD97A310D4F471FF9CB41C42C2D52D9FF5CB107872D14BAB81E430C007DB40.
- Con el ejecutable esbuild de frontend abierto sin permiso de borrado, el comando .\scripts\start.ps1 -BuildOnly compiló Angular en una carpeta temporal, Maven copió los recursos estáticos y ejecutó 88 pruebas, cero fallos y una omitida.
- La ruta .\backend\start.ps1 -Mode Local -SkipBuild sirvió el HTML de Angular integrado con HTTPS 200 en el puerto de prueba 18444, usando el Oracle aislado ya aprovisionado en 11521.
- En repeticiones de la compilación apareció un segundo fallo independiente. La carga directa del binding de Rolldown devolvió “An Application Control policy has blocked this file”. El comando completo con build quedó bloqueado en esas repeticiones. Los controles del equipo se conservaron.
