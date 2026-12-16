# Guía rápida de UNIJUD

## 1. Introducción

La PoC opera con causas, cuentas y credenciales sintéticas. Incluye una API judicial con auditoría, una aplicación Angular y un observatorio de documentación y evidencias. El [informe de validación](../../evidence/run/VALIDACION.md) indica qué escenarios se ejecutaron.

## 2. Arquitectura y estructura

| Ruta | Responsabilidad | Dependencias de ejecución |
|---|---|---|
| `backend/` | Spring Boot, catálogo judicial, acceso, cifrado y auditoría | Oracle 19c aislado y esquemas aprovisionados |
| `frontend/` | Angular, sesión y flujos de consulta | Backend HTTPS para llamadas `/api`. El servidor Angular arranca por separado |
| `observatory/` | Portal estático, indicadores calculados y trazabilidad documental | Catálogo JSON local. Los índices de evidencia son opcionales |
| `docker/` | Imágenes, aprovisionamiento Oracle y archivos Compose | Docker Desktop con motor Linux, contexto `desktop-linux` |
| `scripts/` | Toolchain, arranque local y diagnóstico | PowerShell 7.4+ en Windows x64 |
| `evidence/` | Evidencias preservadas de ejecuciones | Archivos versionados y reportes de ejecución incorporados por el equipo |

```mermaid
flowchart LR
  F[Angular] -->|/api HTTPS| B[Spring Boot]
  B --> O[Oracle aislado]
  E[Catálogo e índices] --> S[Observatorio estático]
```

El build verificado del backend conserva la copia de Angular embebida en el JAR y la sirve en su origen HTTPS.

## 3. Prerrequisitos generales

| Modalidad | Requisito | Preparación |
|---|---|---|
| Todas | Windows x64, PowerShell 7.4+, checkout local | Usa PowerShell 7 y ejecuta los scripts desde la raíz |
| Docker | Docker Desktop, motor Linux y Compose v2 o posterior con `up --wait` | Desde la raíz, `docker --context desktop-linux info` y `docker --context desktop-linux compose version` |
| Docker con backend | Imagen Oracle autorizada y capacidad para 4 GiB de RAM asignados a Oracle | Acepta la licencia y autentícate en tu registro por el procedimiento del equipo |
| Local, backend | Oracle 19c aprovisionado. Temurin 25.0.5.1+2, Maven 3.10.3, Node 24.24.0 con npm incluido | Desde la raíz, `.\scripts\bootstrap.ps1` instala las versiones fijadas y verifica sus hashes |
| Local, Angular y observatorio | Node 24.24.0 con su npm incluido en el lanzador | Desde la raíz, `.\scripts\bootstrap.ps1 -NodeOnly`. El observatorio admite Node 20+ al invocarlo directamente |

La primera preparación requiere acceso a las fuentes aprobadas de imágenes y dependencias. El arranque local jamás aprovisiona contenedores.

## 4. Configuración inicial

Para Docker con backend, en la raíz y en la misma consola desde la que vas a iniciar:

```powershell
$env:ORACLE_19C_IMAGE = 'container-registry.oracle.com/database/enterprise:19.3.0.0'
```

Usa ese valor si esa imagen está autorizada para el entorno. El lanzador prepara archivos sintéticos en `.poc/docker-secrets/{bd,sistema,crypto}`. Si ya existe el volumen Oracle, recupera los archivos de BD y KEK originales ante una ausencia.

Para Local con backend, configura un Oracle 19c exclusivamente de la PoC, con PDB `UNIJUDPDB`, usuarios `UNIJUD_APP`, `AUDIT_OWNER`, `AUDIT_WRITER` y `AUDIT_READER`. Un administrador del Oracle aislado puede usar [la preparación existente](../../docker/oracle/setup/01_poc_users.sh) como referencia de usuarios y grants. Desde la raíz, `.\scripts\start.ps1 -AuditFixtures` prepara las tablas de auditoría con el secreto de `AUDIT_OWNER` en el archivo correspondiente y deja el JAR en ejecución. Detén ese proceso con Ctrl+C antes de usar el orquestador. Flyway crea el catálogo al arrancar Spring. Para el runtime configura las tres credenciales de aplicación de la sección 11.

## 5. Inicio de toda la plataforma

Desde la raíz, `.\start.ps1` pregunta «¿Desea levantar el proyecto utilizando Docker? [S/N]». Para omitir la pregunta, usa `.\start.ps1 -Mode Docker` o `.\start.ps1 -Mode Local`. La salida enumera los componentes que respondieron por HTTP. En modo Local quedan tres consolas con sus logs.

## 6. Backend independiente

```mermaid
flowchart LR
  O[Oracle aprovisionado] --> B[Backend HTTPS]
  B --> H[Respuesta HTTP y auditoría verificada al inicio]
```

| Acción | Comando o comprobación |
|---|---|
| Preparar | Desde la raíz, configura Oracle y credenciales según la sección 4. Perfil de runtime `oracle`. La aplicación usa las credenciales judicial, de escritura y de lectura de auditoría |
| Local | Desde la raíz, `.\backend\start.ps1 -Mode Local`. Requiere Java 25, Maven y Node gestionados por bootstrap |
| Docker | Desde la raíz, fija `ORACLE_19C_IMAGE` como en la sección 4 y ejecuta `.\backend\start.ps1 -Mode Docker`. Arrancan Oracle, el aprovisionador de auditoría y el JAR |
| Compilar y probar | Desde la raíz, `.\scripts\start.ps1 -BuildOnly` ejecuta `npm ci` y build Angular en una carpeta temporal bajo `.poc/`. Maven `clean verify` empaqueta esa salida. El servidor Angular de desarrollo puede seguir abierto |
| Salud | Desde la raíz, `.\status.ps1 -Mode Local -Component Backend` o sustituye `Local` por `Docker`. URL predeterminada [https://127.0.0.1:8443/](https://127.0.0.1:8443/) |
| Logs y parada | Consola Backend y transcripción en `.poc/runtime/` para Local. Desde la raíz, `docker --context desktop-linux logs unijud-app` en Docker. Detén desde la raíz con `.\stop.ps1 -Mode Local -Component Backend` o sustituye por `Docker` |
| Diagnóstico | Comprueba listener, credenciales y esquema de auditoría. Si el navegador pide validar el certificado, compara con el PEM local que imprime el backend |

El backend opera únicamente con el perfil `oracle`. Las pruebas que dependían de H2 quedan pendientes de migración a Oracle aislado y no deben interpretarse como ejecutables hasta completar ese corte.

La cuenta inicial es `consulta-demo`. Usa la clave sintética que indica el lanzador o que inyectaste. Para obtener un TOTP en privado, desde la raíz ejecuta `.\scripts\totp-code.ps1 -SecretFile .poc/docker-secrets/sistema/POC_LOGIN_TOTP_SECRET`. Si usas una semilla por entorno, consulta el proveedor de esa semilla.

Las diez cuentas de ingreso exigen clave y semilla TOTP. Si falta el par de cualquiera, el proceso no arranca. La tabla de la sección Cuentas de prueba lista usuario, rol, tribunal, clave y semilla.

## 7. Frontend independiente

```mermaid
flowchart LR
  A[Angular HTTPS] -->|/api por proxy| B[Origen HTTPS del backend]
```

| Acción | Comando o comprobación |
|---|---|
| Local | Desde la raíz, `.\frontend\start.ps1 -Mode Local` prepara Node 24.24.0 y dependencias fijadas mediante `npm ci`. Para iniciar en primer plano con Node ya instalado, desde `frontend/` ejecuta `npm ci` y `npm start` |
| Docker | Desde la raíz, `.\frontend\start.ps1 -Mode Docker`. El contenedor ejecuta el servidor Angular de desarrollo |
| API | `frontend/proxy.conf.mjs` reenvía `/api` al backend de la PoC. Configura `UNIJUD_BACKEND_URL` en la consola de arranque si necesitas otro origen HTTPS. Por defecto usa el backend en loopback Local o el servicio `app` por DNS Docker |
| Build y pruebas | Desde `frontend/`, `npm ci` y `npm run build` generan `dist/unijud/browser`. Este paquete no define `npm test`. Desde la raíz, `.\scripts\start.ps1 -BuildOnly` ejecuta la verificación del repositorio que incluye Angular |
| Acceso | [https://127.0.0.1:4200/](https://127.0.0.1:4200/). En Docker el puerto 4200 queda en las interfaces del host. Otro equipo usa `https://<ip-del-host>:4200/`. El certificado es el de desarrollo y el navegador remoto muestra un aviso. `/api` sigue saliendo por el proxy del contenedor. La API directa permanece en loopback |
| Logs y parada | Consola Frontend y transcripción local. Desde la raíz, `docker --context desktop-linux compose -f docker/compose/ui.yaml logs frontend` o `.\stop.ps1 -Mode Local -Component Frontend`. Para parar el contenedor usa `-Mode Docker` |
| Diagnóstico | Ante error de proxy, verifica el origen con `status.ps1` desde la raíz. `UNIJUD_BACKEND_URL` dentro de Docker debe ser alcanzable desde el contenedor |

## 8. Observatorio independiente

```mermaid
flowchart LR
  C[Catálogo JSON] --> B[Build con Node y Tailwind]
  E[Índices disponibles] --> B
  B --> O[Portal estático]
```

| Acción | Comando o comprobación |
|---|---|
| Local | Desde la raíz, `.\observatory\start.ps1 -Mode Local`. Instala con `npm ci` y regenera `dist/` |
| Docker | Desde la raíz, `.\observatory\start.ps1 -Mode Docker`. La imagen publica una instantánea del catálogo incluido en el contexto |
| Build, pruebas y actualización | Desde `observatory/`, con Node 20+ y npm, `npm ci`, `npm run validate`, `npm test`, `npm run build`. Luego `npm run update` inventaría rutas del checkout y archiva la instantánea. `npm run serve` inicia directamente en primer plano |
| Datos | `observatory/data/` contiene el catálogo y referencias históricas. `OBSERVATORY_EVIDENCE_DIR` permite cambiar la carpeta raíz de índices en builds locales. Véase [Observatorio](../../observatory/README.md) |
| Disponibilidad | [http://127.0.0.1:4173/](http://127.0.0.1:4173/) y, en Docker, el puerto 4173 en las interfaces del host para otro equipo de la red. El portal muestra ausencia de índices externos y conserva la procedencia de las afirmaciones históricas |
| Logs y parada | Consola Security Observatory y transcripción local. Desde la raíz, `docker --context desktop-linux compose -f docker/compose/ui.yaml logs observatory` o `.\stop.ps1 -Mode Local -Component Observatory`. Para parar el contenedor usa `-Mode Docker` |

## 9. Docker

| Paso | Acción desde la raíz | Criterio de listo |
|---|---|---|
| 1 | Fija `ORACLE_19C_IMAGE` cuando selecciones backend o All | Imagen autorizada |
| 2 | `.\start.ps1 -Mode Docker` | Oracle sano, auditoría en código 0, app, Angular y observatorio sanos y accesibles desde Windows |
| 3 | `.\stop.ps1 -Mode Docker` | Contenedores del proyecto detenidos y volumen Oracle conservado |

```mermaid
flowchart LR
  Oracle --> Audit[Provisión de auditoría]
  Audit --> App[Backend HTTPS]
  Web[Angular] -. API .-> App
  Observatorio
```

Compose usa `docker/compose/compose.yaml` para el backend y `docker/compose/ui.yaml` para los dos portales. El build usa caché. Con `-SkipBuild` requiere imágenes ya generadas para los servicios seleccionados. La red de la base queda separada de la red compartida por la app y Angular. Los puertos publicados se vinculan a loopback.

La primera creación de Oracle puede tomar varios minutos. El lanzador espera hasta 30 minutos por la disponibilidad de Compose. Para ver el avance durante esa espera, desde otra consola ejecuta `docker --context desktop-linux logs --tail 30 unijud-oracle`.

## 10. Local sin Docker

Desde la raíz, `.\start.ps1 -Mode Local` valida puertos y el listener Oracle antes de abrir las consolas **UNIJUD — Backend**, **UNIJUD — Frontend** y **UNIJUD — Security Observatory**. Un listener accesible es el primer requisito. La aplicación verifica que puede usar sus conexiones al arrancar. Si falla un inicio, usa la ruta de log indicada para revisar la causa.

## 11. Variables de entorno

Configúralas en la consola desde la que arrancas. Las credenciales y claves deben ser sintéticas.

| Variable | Uso y valor predeterminado |
|---|---|
| `ORACLE_19C_IMAGE` | Obligatoria para Docker con backend. Registro autorizado |
| `UNIJUD_ORACLE_PORT` | Puerto Oracle publicado en Docker. `1521` |
| `UNIJUD_PORT` / `SERVER_PORT` | Puerto del backend en Docker / Local. `8443` |
| `UNIJUD_FRONTEND_PORT` / `OBSERVATORY_PORT` | Angular `4200` / observatorio `4173` |
| `UNIJUD_BACKEND_URL` | Origen HTTPS del proxy Angular. Local usa `SERVER_PORT`; Docker usa `https://app:8443` |
| `SPRING_DATASOURCE_URL` / `USERNAME` / `PASSWORD` | En Local, URL `jdbc:oracle:thin:@//127.0.0.1:1521/UNIJUDPDB`, usuario `UNIJUD_APP` y clave de archivo `ORACLE_JUDICIAL_PASSWORD` como respaldo. Las variables de usuario y clave llevan prefijo completo `SPRING_DATASOURCE_` |
| `POC_AUDIT_JDBC_URL` | En Local, misma URL que el catálogo salvo configuración explícita |
| `POC_AUDIT_DB_WRITER_PASSWORD`, `POC_AUDIT_DB_READER_PASSWORD` | En Local, respaldo en archivos homónimos de `.poc/docker-secrets/bd/` |
| `POC_LOGIN_PASSWORD`, `POC_LOGIN_TOTP_SECRET` | En Local, identidad de demostración. Si faltan, el lanzador usa o genera los archivos sintéticos |
| `POC_KEK_V1` | KEK persistente de archivos o entorno para los flujos cifrados locales |
| `OBSERVATORY_EVIDENCE_DIR` | En builds locales, raíz alternativa para los índices. Predeterminado `evidence/` del checkout |

## 12. Puertos y URLs

| Componente | URL o destino predeterminado |
|---|---|
| Backend | `https://127.0.0.1:8443/` |
| Frontend | `https://127.0.0.1:4200/` y, en Docker, `https://<ip-del-host>:4200/` |
| Observatorio | `http://127.0.0.1:4173/` y, en Docker, `http://<ip-del-host>:4173/` |
| Oracle aislado | Puerto `1521` en todas las interfaces del host, servicio `UNIJUDPDB`. Desde esta máquina sigue valiendo `127.0.0.1`. Desde otro equipo de la red privada usa la IPv4 de la Wi-Fi |

## 13. Ciclo de vida

Desde la raíz:

```powershell
.\start.ps1 -Help
.\status.ps1 -Mode Local
.\restart.ps1 -Mode Local -Component Frontend -SkipBuild
.\stop.ps1 -Mode Docker -Component Backend
```

Todos los comandos aceptan `All`, `Backend`, `Frontend` y `Observatory`. `All` es el valor predeterminado. `-SkipBuild` en arranque y reinicio reutiliza dependencias instaladas, JAR, portal compilado o imágenes, según el componente. La parada local acota la operación al árbol del proceso registrado por el lanzador. Ctrl+C en una consola ejecuta la parada del componente en primer plano. En Docker, la parada selectiva de Backend deja Oracle disponible. All incluye los contenedores de infraestructura y concede hasta dos minutos a Oracle para cerrar.

`restart.ps1` ejecuta parada y arranque. Utiliza la misma consola o repite antes la configuración de puertos, imagen y Oracle usada durante el primer arranque. Si falla la configuración del nuevo arranque, el servicio anterior queda detenido.

## 14. Logs y diagnóstico

Desde la raíz, consulta `.poc/runtime/` para los logs locales. En Docker, `docker --context desktop-linux logs unijud-oracle` y `docker --context desktop-linux logs unijud-app` muestran cada etapa. Para portales, usa `docker --context desktop-linux compose -f docker/compose/ui.yaml logs frontend observatory`. Conserva los logs en el entorno de la PoC y omite secretos al compartir extractos.

## 15. Problemas frecuentes

| Síntoma | Acción |
|---|---|
| Motor Docker deniega acceso | Arranca Docker Desktop con el contexto Linux y verifica acceso con el comando de la sección 3 |
| Puerto ocupado | Identifica al dueño, conserva servicios ajenos y usa las variables de puerto para elegir uno libre |
| Falta Oracle o la auditoría | Aprovisiona la PDB, usuarios y tablas sintéticos según la sección 4. Comprueba las dos URL JDBC y las credenciales |
| `-SkipBuild` falla | Vuelve a ejecutar el mismo comando sin ese parámetro |
| Falta un reporte en el observatorio | Verifica la ruta de índices y regenera el portal cuando los archivos estén disponibles |
| Proxy devuelve error | Comprueba la salud del backend y el origen informado al proceso Angular |

## 16. Validación del entorno

Desde la raíz, ejecuta `.\status.ps1 -Mode Local` o `.\status.ps1 -Mode Docker`. Abre las URLs correspondientes. Si el backend está disponible, entra como `consulta-demo` con TOTP. La consulta de causa usa `/api/v1/modelo/causas`. El observatorio conserva la procedencia y el estado de cada prueba. Abre [RUN-01 a RUN-18](../../evidence/run/VALIDACION.md) para consultar la evidencia de arranque.

## Tablas y datos

```mermaid
flowchart LR
  A[Usuarios Oracle] --> B[Bitácora AUDIT_OWNER]
  B --> C[Flyway del catálogo]
  C --> D[Sobres cifrados]
```

| Responsable | Resultado |
|---|---|
| `docker/oracle/setup/01_poc_users.sh` | Usuarios sintéticos y permisos iniciales |
| `--provision-audit` en local | Tablas de bitácora del modelo y delegación de causa |
| Flyway `db/migration-oracle` | Causas, perfiles, documentos y registro RIT desde V1 hasta V6 |
| Runtime con `POC_CRYPTO_SEED_FIXTURES=true` | Carga inicial de sobres con KEK persistente |

## Criptografía con OpenBao Transit

OpenBao es un servicio adicional para el vertical de criptografía con Oracle. Su Compose se administra por separado de `start.ps1`. La consulta del 14/12/2026 encontró el gestor inicializado y desellado. Las escrituras protegidas requieren dos copias independientes, respaldo Oracle, recuperación verificada y aprobación v2. [Procedimiento](../../infra/crypto-poc/README.md) · [Estado observado](../../evidence/crypto/HARDENING-2026-12-14.md)

```mermaid
flowchart LR
  O[Oracle aislado] --> B[Backend con Transit habilitado]
  B -->|TLS en red privada| K[OpenBao Transit]
  K --> R[Raft y auditoría persistentes]
  R --> C[Respaldos independientes y restauración]
```

| Paso | Acción desde la raíz | Criterio de listo |
|---|---|---|
| 1. Preparar | Inicia Docker Desktop con motor Linux y prepara Oracle aislado para el vertical. Ejecuta `./infra/crypto-poc/scripts/new-tls.ps1`. Si la identidad TLS ya existe, el script valida la CA, el certificado, la clave y el nombre `openbao` antes de reutilizarla. Restringe la clave privada al operador. | La identidad TLS fue creada o validada para reutilización. |
| 2. Levantar | `docker --context desktop-linux compose -f infra/crypto-poc/compose.yaml up -d --wait` | El contenedor responde a su healthcheck. Su red es interna y no publica el puerto a Windows. |
| 3. Consultar estado | `docker --context desktop-linux compose -f infra/crypto-poc/compose.yaml exec -T openbao bao status` | Revisa `Initialized` y `Sealed`. Una instancia sellada puede informar salida 2 y seguir sana para preceremonia. |
| 4. Verificar recuperación | El operador y los custodios reúnen dos copias independientes, respaldo Oracle y SCN. Siguen el [runbook](../security/crypto/RUNBOOK-RECUPERACION.md) en un destino nuevo y registran los canarios recuperados. | La autoridad recibe evidencia suficiente para decidir la aprobación. |
| 5. Conectar el vertical | El DBA aplica los scripts de activación y privilegios con pin cerrado. Configura `unijud.transit.enabled` con las propiedades del [contrato v2](../security/crypto/CONTRATO-ACTIVACION.md), una CA, un bundle firmado y la identidad temporal del [Agent](../security/crypto/CONTRATO-IDENTIDAD.md). Docker usa los overlays del [arranque optativo](../crypto/oracle-transit.md#arranque-optativo). En Local usa una ruta autorizada y DNS incluido en el certificado. | TLS y el origen corresponden al despliegue. Solo la recuperación aprobada y el pin vigente permiten confirmar escrituras protegidas. |
| 6. Detener | En un laboratorio desechable o con autorización para la instancia original, ejecuta `docker --context desktop-linux compose -f infra/crypto-poc/compose.yaml stop`. | El contenedor se detiene y los volúmenes Raft y de auditoría se conservan. |

Para diagnóstico usa `docker --context desktop-linux compose -f infra/crypto-poc/compose.yaml logs openbao` y comparte solo extractos redactados. El script `preflight.ps1` recrea el contenedor y corresponde únicamente a la comprobación previa a la ceremonia descrita en el README. La recuperación usa un destino nuevo bajo el [runbook de continuidad](../crypto/continuidad.md).

## Cuentas de prueba

Excepción de esta PoC: las claves y semillas TOTP sintéticas de `.poc/docker-secrets/sistema/` quedan aquí para que otra persona configure el mismo ingreso. El código TOTP de seis dígitos cambia cada 30 segundos; la semilla es la que se carga en el autenticador. Microsoft Authenticator usa «Otra cuenta», SHA1, 6 dígitos y 30 segundos.

```mermaid
flowchart LR
  A[Semilla en .poc] --> B[Arranque inyecta la propiedad]
  B --> C[Pantalla pide clave y código de 6 dígitos]
```

| Usuario | Rol | Tribunal | Clave | Semilla TOTP |
|---|---|---|---|---|
| `consulta-demo` | CONSULTOR | CIVIL-01 | `15014CFB582D72860985517C02991A48CEC4DA360D29B20D811514E6CB4CE548` | `WZB6C7CZOPY4GJGMDT7DW3IH5BQBZYKE` |
| `lector-civil` | JUEZ | CIVIL-01 | `E43DEE74D401DB1F683CD837B267F685173C4A27E87E37A8937C6E6FDAB82A07` | `SRTJRN5KV5KBODGEFCG2XW4CU7CVR47I` |
| `lector-laboral` | JUEZ | LABORAL-01 | `C017F0BACF61A533C4E5AB8B96D2A5BDC4B819DD94A4DC4E39CEAA33BA01CE2E` | `SGWXDAIYS3Q333MD2D6QHJT6DMGYNLSF` |
| `auditor-demo` | AUDITOR | ámbito institucional, sin tribunal en la semilla | `F3562A3BDC81B729EB776E750052CE4EC559B7934BD4B4CC712B2682EFDE01BF` | `BIJ7PI7FJUQ6U4QHT72W6DXIP3N344CM` |
| `admin-demo` | ADMINISTRADOR_SISTEMA | ámbito institucional, sin tribunal en la semilla | `917C56EDFD5E79F8D0EB14CC3C0D30B3DCD6684286832A89A11422F4B42717D9` | `MNT5C7K2YZJOYDRHTP2QTM35ZDI3P6WP` |
| `soporte-demo` | fuera del modelo de aceptación | no está en `05-cuentas-sinteticas.sql` | `40155C91563E37ACA1A155529D519CBE4969308F5425A7D2B74945FFECF70145` | `HCKHWFBOHW4MBTLRHKYNUQSROXZFOKXV` |
| `seguridad-demo` | ADMINISTRADOR_SEGURIDAD | sin tribunal en la semilla | `2F866BA4DC902E5AAF1F4661A93EE7A93525292C0E1B8A354DCAB8F2168F6C4E` | `JYDMBGIHGB3ULC3GEXW3F6BK5MGJEIQF` |
| `tribunal-demo` | ADMINISTRADOR_TRIBUNAL | CIVIL-01 | `0D2C3EF4EC14650B3959C969A0764E5B19026BF15F25CAD46E2924297FB547A2` | `IGIIEM3CME5IRMVBVFOY4B6VTJPRSPHY` |
| `ingresador-demo` | INGRESADOR | CIVIL-01 | `3FBC89EE16B91789A39BBF10A0EFA392C9FC5B6312AA7A8BFABEB9C22927EE8D` | `ZLJ6CWRHFLAI3HPZR67PY67UBAJPXZZL` |
| `tramitador-demo` | TRAMITADOR | CIVIL-01 | `981934BC5CD1838C02626E259AEC35EC76AAA2903981D2DE7A663879EE26F021` | `S77CFTJ3FT4DOHVY7PYFW7YAPXY3I3MK` |

Las diez cuentas exigen clave y semilla. Si falta el archivo de una, el arranque se detiene.
