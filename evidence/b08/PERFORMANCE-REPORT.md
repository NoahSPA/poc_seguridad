# B08 · Informe de rendimiento

Ejecución del 10 de diciembre de 2026 a las 17:43 UTC. Spring Boot 4.0.10 y Tomcat sirvieron la API por HTTPS en loopback con JDK 21.0.13.1+2 y H2 2.4.240. El catálogo y los perfiles usaron H2 en memoria. Los grants y la auditoría durable usaron H2 en archivo temporal. El host Windows 11 tenía un Intel Core i7-13620H con 16 procesadores lógicos y 15,67 GiB de RAM visibles. [Entorno registrado](entorno.txt)

## Reproducción

```powershell
.\scripts\start.ps1 -BuildOnly
.\scripts\measure-b08.ps1
```

El script usa las herramientas del repositorio y genera un certificado efímero para HTTPS. El cliente confía solo en ese certificado y comprueba la IP del servidor. El script aparta las variables de arranque `POC_*` y `SPRING_*` durante la ejecución y las restaura al terminar. Los CSV se escriben en un directorio nuevo bajo `backend/target/b08` por defecto o en una ruta nueva indicada mediante `-Results`. La medición abre 10 sesiones para la identidad sintética beneficiaria de un grant de 30 minutos. El login y la creación del grant ocurren antes del tramo medido. Se prueban 1 y 10 sesiones, con 10 operaciones de calentamiento por escenario y dos repeticiones de 40 operaciones por flujo y nivel. Cada cliente reutiliza conexiones y mantiene una operación en curso por sesión. La prueba impone 10 s por solicitud y 30 s por lote, y aborta ante una respuesta inesperada.

La consulta pública devuelve 113 bytes de metadatos sintéticos. La reservada devuelve un adjunto sintético de 67 bytes tras CSRF, desafío, firma Ed25519, autorización por causa con lectura de grants, descifrado autenticado y auditoría durable. El reloj controlado separa las ventanas de rate limit entre repeticiones, con los límites activos y el mismo límite de contenido de 60 por minuto. Cada adjunto medido se contrastó con una fila durable de autorización de entrega usando su ID de solicitud, fuera del tramo cronometrado. Hay 320 operaciones medidas, cero errores, cero respuestas inesperadas y 160 de 160 eventos correlacionados de entrega.

## Latencia observada

Valores en ms. Cada fila agrupa 80 muestras y usa rango más próximo, `ceil(p × N)`. La latencia de extremo a extremo reservada incluye obtener CSRF, solicitar el desafío, firmar y descargar. El HTTP final mide solamente la solicitud de descarga. Las etapas de servicio registran tiempos anidados, por lo que sus percentiles no se suman.

| Flujo y etapa | Sesiones | p50 | p95 | p99 |
| --- | ---: | ---: | ---: | ---: |
| Pública, extremo a extremo | 1 | 2,544 | 3,772 | 13,966 |
| Pública, extremo a extremo | 10 | 2,071 | 2,779 | 2,984 |
| Pública, servicio | 1 | 0,216 | 0,381 | 0,723 |
| Pública, servicio | 10 | 0,131 | 0,557 | 1,081 |
| Reservada, extremo a extremo | 1 | 40,224 | 240,601 | 251,197 |
| Reservada, extremo a extremo | 10 | 36,420 | 49,542 | 57,557 |
| Reservada, HTTP final | 1 | 34,968 | 235,704 | 245,669 |
| Reservada, HTTP final | 10 | 29,563 | 44,141 | 50,654 |
| Reservada, servicio de entrega | 1 | 32,062 | 232,439 | 242,588 |
| Reservada, servicio de entrega | 10 | 25,882 | 41,495 | 46,849 |
| Autorización con grants | 1 | 16,152 | 212,288 | 217,937 |
| Autorización con grants | 10 | 13,805 | 22,270 | 23,912 |
| Lectura de grants | 1 | 15,843 | 211,700 | 217,214 |
| Lectura de grants | 10 | 13,618 | 22,130 | 23,775 |
| Descifrado envelope con desenvoltura de DEK | 1 | 0,381 | 0,618 | 0,998 |
| Descifrado envelope con desenvoltura de DEK | 10 | 0,261 | 0,426 | 1,636 |
| Auditoría durable | 1 | 15,052 | 20,626 | 29,315 |
| Auditoría durable | 10 | 12,670 | 22,271 | 23,951 |

Los lotes duraron de 8,7 ms a 2,68 s. El CSV registra tiempo de CPU acumulado del proceso que aloja el cliente y el servidor, y heap usado antes y después de cada lote. La CPU registrada por lote fue de 0 a 4,80 s de CPU. Un cero se observó en un lote de 8,7 ms, por debajo de la resolución observada del contador. Las instantáneas de heap estuvieron entre 33,3 y 93,6 MiB y están sujetas al recolector. La instrumentación de prueba añade sobrecarga a las llamadas de servicio. Los resultados miden API sobre loopback, sin renderizado Angular ni latencia de red externa. [Muestras](latencias.csv) · [Recursos y resultados por lote](ejecuciones.csv)

## Gate G7

| Objetivo propuesto p95 | Resultado en esta muestra |
| --- | --- |
| Pública ≤150 ms | Alcanzado en ambos niveles. |
| Reservada ≤250 ms | Alcanzado en ambos niveles. A 1 sesión, las dos repeticiones dieron 249,397 y 50,859 ms. |
| Autorización ≤25 ms | Excedido a 1 sesión. Los dos lotes dieron 214,00 y 18,85 ms. A 10 sesiones dieron 23,01 y 20,37 ms. La segunda corrida también excedió el objetivo a 10 sesiones. |
| Auditoría ≤30 ms | Alcanzado en la primera corrida. La segunda excedió el objetivo a 10 sesiones. |
| Adjunto de 1 MB ≤500 ms | Sin evaluar. El fixture medido pesa 67 bytes. |

**G7 sigue abierto.** La lectura de grants concentra la cola lenta observada en el primer lote reservado con una sesión. Las muestras no aíslan su causa. Antes de ampliar a 25 o 50 sesiones, conviene estabilizar el calentamiento y separar conexión H2, ejecución SQL y espera del host. Los tamaños, la duración y la topología limitan la extrapolación a producción.

## Segunda corrida

La ejecución del script revisado a las 17:45 UTC completó otras 320 operaciones y verificó otras 160 filas durables, sin errores ni eventos faltantes. El p95 público fue 3,325 y 3,382 ms con 1 y 10 sesiones. El p95 reservado fue 232,530 y 72,539 ms. El p95 de autorización fue 209,767 y 31,915 ms y el de auditoría fue 20,722 y 33,846 ms. El aumento observado en la auditoría con 10 sesiones deja su objetivo abierto junto al de autorización. [Entorno](repeticion/entorno.txt) · [Muestras](repeticion/latencias.csv) · [Resultados por lote](repeticion/ejecuciones.csv)

## Huellas SHA-256

| Archivo | SHA-256 |
| --- | --- |
| `latencias.csv` | `862ad9b68946aca6c9452dcc3e71900aac07a6cb7da731a749934658d584c3b6` |
| `ejecuciones.csv` | `3825d8241feca4705874486875b6eb3ae065d47f042323f188be152935afc074` |
| `AuditIntegrationTest.java` | `e8c4ea962499409210fdb0bbb2a72c539f55e06caf3bc4902f7f4ec50678f025` |
| `PerformanceMeasurements.java` | `65fa7343c67ff70ce750906a7e6f2164a957470a89b1043c39693b1c7a744457` |
| `measure-b08.ps1`, primera corrida | `66d97b928684788081d5f657d046d1e1480bc989be1d9a07b92202a561c9af29` |
| `measure-b08.ps1`, segunda corrida | `2c9684cedfd23474dc4b0ad316011d6190052a46f87bc8ff3527add41e1529a9` |

[Resiliencia SEC-035 y huella del JAR](SEC-035.md)
