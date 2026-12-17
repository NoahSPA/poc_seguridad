# G7 · Rendimiento con un adjunto de 1 MiB

El 10 de diciembre de 2026 se comparó la conexión JDBC directa con un pool para la cuenta escritora de H2. La línea base y las dos corridas posteriores usaron HTTPS sobre loopback, Windows 11, Intel Core i7-13620H, 16 procesadores lógicos, 15,67 GiB de RAM, JDK 21.0.13.1+2, Spring Boot 4.0.10 y H2 2.4.240. El catálogo judicial residió en H2 en memoria. Grants y bitácora se mantuvieron en un archivo H2 temporal.

## Diagnóstico y cambio

La línea base reprodujo el pico. Con una sesión, el p95 de autorizar fue **211,296 ms** y el de leer grants fue **210,751 ms**. Con diez sesiones, la autorización llegó a **36,810 ms** y la auditoría a **35,803 ms**. Las dos rutas obtenían conexiones JDBC directas contra el mismo archivo. Por defecto H2 cierra la base al cerrarse la última conexión. La lectura de grants medida incluye adquisición, consulta y liberación de la conexión. El comparativo respalda el coste del ciclo de conexión como factor del pico. La medición no descompone el coste de apertura y cierre, SQL y espera del almacenamiento. [Muestras de la línea base](antes/latencias.csv) · [Comportamiento de H2 al cerrar la última conexión](https://h2database.github.io/html/features.html#closing_a_database)

La cuenta escritora ahora utiliza HikariCP, ya incluido en el proyecto. El pool conserva una conexión inactiva cuando es posible, admite hasta diez y limita la espera de adquisición a un segundo. JDBC y el gestor de transacciones usan ese mismo pool. La cuenta de pesquisa conserva su acceso directo y separado. El pool se cierra al detener la aplicación. [Configuración](../../backend/src/main/java/cl/unijud/poc/audit/AuditStorage.java)

H2 conserva `ACCESS_MODE_DATA=rws`, `WRITE_DELAY=0` y los roles originales. Cada entrega vuelve a consultar los permisos vigentes y confirma la inserción de auditoría antes de escribir el adjunto. El commit para mutaciones de grants sigue incluyendo su evento de auditoría. [Configuración H2](../../backend/src/main/java/cl/unijud/poc/audit/AuditDatabase.java) · [Confirmación de auditoría](../../backend/src/main/java/cl/unijud/poc/audit/AuditTrail.java)

## Reproducir y leer la evidencia

```powershell
.\scripts\start.ps1 -BuildOnly
.\scripts\measure-b08.ps1 -LargeAttachment
```

Cada corrida ejecutó dos lotes de 40 operaciones medidas por flujo y nivel, con diez operaciones de calentamiento antes de cada lote. Se midieron 1 y 10 sesiones autenticadas de la misma identidad sintética y hasta una operación en curso por sesión. El reloj controlado separó ventanas y el límite de contenido de 60 solicitudes por minuto siguió activo. Las consultas públicas devolvieron 113 bytes y las reservadas exactamente **1.048.576 bytes**. El adjunto se generó en memoria, se sembró con AES-GCM envelope y se comparó byte a byte como texto ASCII en cada descarga. El cliente pidió un desafío y firmó cada solicitud. El contraste de respuestas y filas de auditoría se hizo fuera del tiempo de extremo a extremo.

Los CSV guardan observaciones en ns, etapas inclusivas, CPU de proceso y heap antes y después de cada lote. El p95 usa rango más próximo. La latencia reservada de extremo a extremo incluye CSRF, desafío, firma y descarga. Los tiempos de HTTP final y servicio están en las muestras. Cliente, servidor y pruebas comparten JVM. El gate evalúa este entorno local con 1 y 10 sesiones. El plan propone 25 y 50 para una caracterización posterior de capacidad.

- Línea base. [Entorno](antes/entorno.txt) · [Latencias](antes/latencias.csv) · [Lotes](antes/ejecuciones.csv)
- Pool, primera corrida. [Entorno](pool-1/entorno.txt) · [Latencias](pool-1/latencias.csv) · [Lotes](pool-1/ejecuciones.csv)
- Pool, segunda corrida. [Entorno](pool-2/entorno.txt) · [Latencias](pool-2/latencias.csv) · [Lotes](pool-2/ejecuciones.csv)

## Resultado del gate

La tabla usa el **mayor p95 de cualquier lote** por nivel y variante, en ms. Los objetivos aplican a los lotes con pool. El presupuesto de 250 ms se evalúa también con el archivo de 1 MiB. [p50, p95 y p99 por lote y etapa](percentiles.csv)

| Etapa | Sesiones | Línea base | Con pool | Objetivo |
| --- | ---: | ---: | ---: | ---: |
| Pública, extremo a extremo | 1 | 4,24 | 4,00 | ≤150 |
| Pública, extremo a extremo | 10 | 3,27 | 13,46 | ≤150 |
| Reservada de 1 MiB, extremo a extremo | 1 | 246,95 | 50,21 | ≤250 y ≤500 para 1 MB |
| Reservada de 1 MiB, extremo a extremo | 10 | 98,69 | 83,90 | ≤250 y ≤500 para 1 MB |
| Autorización con grants | 1 | 215,61 | 1,29 | ≤25 |
| Autorización con grants | 10 | 36,81 | 13,03 | ≤25 |
| Lectura de grants | 1 | 214,72 | 0,47 | — |
| Lectura de grants | 10 | 36,50 | 11,99 | — |
| Auditoría durable | 1 | 21,81 | 6,22 | ≤30 |
| Auditoría durable | 10 | 35,80 | 16,13 | ≤30 |

**G7 verificado para la PoC con 1 y 10 sesiones.** Las dos corridas con el pool completaron 640 operaciones sin errores, respuestas inesperadas ni eventos críticos faltantes. Se comprobaron 320 filas correlacionadas de entrega durable. La línea base añadió 320 operaciones y 160 filas comprobadas. La segunda corrida conservó más latencia a diez sesiones que la primera y todos sus lotes quedaron bajo los objetivos.

## Regresión de seguridad y huella

El build completo a las 19:00 UTC aprobó 43 pruebas. El benchmark HTTPS optativo se ejecutó por separado. La suite incluye SEC-024 y SEC-035, revocación de permisos del usuario escritor y recuperación, revocación de grants y rollback atómico cuando la escritura del evento falla. También verifica que una entrega exitosa calienta el pool antes de retirar `INSERT` o configurar `WRITE_DELAY=500`, y que esos fallos bloquean la descarga sin registrar una liberación. Los privilegios de escritor y lector se verificaron contra los clientes reales de la aplicación. Una revisión independiente verificó el uso del mismo `DataSource` en JDBC y transacciones y el tamaño exacto del fixture. [Suite de resiliencia](../../backend/src/test/java/cl/unijud/poc/audit/AuditIntegrationTest.java)

SHA-256 del JAR final `b2e88b85ee9110d51218b3c5fc16cd4a354015d09c5b677bb7956ecd8840c374`. SHA-256 del script del benchmark `761af47ab99bf04fc71da22ad42e89361b8a603f9e1b5ffa87ce4d42aab50ad7`. La última réplica incluye la verificación de acceso a la bitácora al arrancar. Esa verificación y el calentamiento quedan fuera de la ventana de medición.

## Ampliación de capacidad · 17 de diciembre de 2026

No forma parte del cierre publicado de G7. Ese cierre sigue siendo 1 y 10 sesiones con el adjunto de 1 MiB.

El ensayo `measuresPublicAndDelegatedContentOverHttps` abrió 50 sesiones de `consulta-demo` contra Oracle aislado. La consulta pública respondió 200 en los cuatro niveles. A 50 sesiones hubo dos lotes de 50 operaciones, 0 errores y 113 bytes. El alta de grant respondió 503, así que la ruta reservada no se midió. La inactividad de esa JVM de ensayo fue PT3H para que el reloj de los TOTP no venciera las primeras sesiones. El límite de contenido siguió en 60. [CSV](capacidad-50/ejecuciones.csv)
