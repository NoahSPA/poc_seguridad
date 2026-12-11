# G5 · Cadena de suministro de UNIJUD

Verificación del 10 de diciembre de 2026, 22:25–22:26 UTC, en Windows y con análisis estático en contenedores locales. La aplicación analizada coincide con el JAR reproducible de G6. Su SHA-256 es `b2e88b85ee9110d51218b3c5fc16cd4a354015d09c5b677bb7956ecd8840c374`. El build verificado aprobó 45 pruebas. [Build de referencia](../g6/RESILIENCIA.md)

## SBOM y dependencias

| Artefacto | Componentes | Origen |
| --- | ---: | --- |
| [Backend empaquetado](dependencies-verified/backend-runtime.cdx.json) | 49 | Cada JAR de `BOOT-INF/lib` se asoció por SHA-256 a una coordenada de la caché Maven. El JAR auxiliar de Spring Boot se cotejó con su copia dentro del empaquetador. |
| [Backend de pruebas](dependencies-verified/backend-test.cdx.json) | 86 | Classpath que usó Surefire con el servidor HTTP de integración, incluido el conjunto de dependencias de pruebas. |
| [Angular](dependencies-verified/frontend.cdx.json) | 379 | Lockfile, con dependencias de desarrollo y variantes opcionales de plataforma. |
| [Observatorio](dependencies-verified/observatory.cdx.json) | 69 | Lockfile separado del portal estático, que se distribuye aparte del JAR. |

Los cuatro inventarios son CycloneDX 1.5. npm 11.21.3 generó los dos SBOM npm directamente desde los lockfiles. El script exigió origen en el registro público e integridad en cada lockfile. Los paquetes incluidos dentro de un tarball heredan la verificación de integridad del paquete contenedor y se consultaron como coordenadas propias. Los SBOM Maven son inventarios de componentes con hashes y no incluyen el grafo de dependencias. [Comando npm SBOM](https://docs.npmjs.com/cli/commands/npm-sbom/) · [Script de inventario](../../scripts/verify-dependencies.ps1)

**SCA.** OSV consultó 498 coordenadas únicas Maven y npm y devolvió cero coincidencias para el inventario a las 22:25:53 UTC. El control positivo consultó una versión pública histórica de Log4j fuera de la PoC y recibió ocho avisos. Solo se enviaron nombres, ecosistemas y versiones de paquetes públicos. La respuesta del servicio no identifica una revisión íntegra de su base, por lo que la evidencia conserva la hora UTC y el inventario exacto. [Entrada](dependencies-verified/osv-input.json) · [Resultado y control](dependencies-verified/osv-results.json) · [API de OSV](https://google.github.io/osv.dev/post-v1-querybatch/)

## Detección de secretos

Gitleaks v8.30.1 devolvió cero coincidencias en 180 archivos del árbol disponible y en el JAR, con profundidad de archivo de un nivel. El control positivo detectó una clave RSA generada exclusivamente para la prueba y devolvió código 1. El escáner corrió en un contenedor sin red. Los reportes persistidos contienen solo regla, ubicación y estado. El escaneo excluyó cachés, dependencias instaladas, temporales de la PoC y artefactos intermedios. [Reporte Gitleaks](source-verified/gitleaks.json) · [Archivos examinados](source-verified/source-files.txt)

## Análisis estático

Semgrep 1.188.0 analizó 37 archivos con seis reglas locales de Java, JavaScript y TypeScript, sin acceso a red. Encontró dos advertencias de concatenación SQL. Ambas se cerraron como falsos positivos de inyección. Se concatenan únicamente constantes con literales y los valores de RIT y versión KEK se enlazan mediante parámetros JDBC. El análisis cubre los patrones definidos y admite ampliar reglas en otro corte. [Reporte Semgrep](source-verified/semgrep.json) · [Reglas](../../scripts/g5-semgrep.yml) · [Consulta por RIT](../../backend/src/main/java/cl/unijud/poc/cryptography/ReservedDocumentStore.java#L26) · [Consulta de versión](../../backend/src/main/java/cl/unijud/poc/cryptography/ReservedDocumentStore.java#L49)

## Reproducción

Ejecutar desde la raíz de la PoC. Las dos imágenes oficiales se descargaron de sus registros públicos y se fijaron por digest. Los escáneres se ejecutan con esas imágenes locales y sin red.

```powershell
.\scripts\start.ps1 -BuildOnly
.\scripts\verify-dependencies.ps1 -Results backend/target/g5-dependencies -QueryOsv

$gitleaks = 'ghcr.io/gitleaks/gitleaks@sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f'
$semgrep = 'semgrep/semgrep@sha256:6b9720fe4840fd9469f9189ce61a8cfa5ff6200c786e7ef5a822c3ec58f880c8'
docker pull $gitleaks
docker pull $semgrep
.\scripts\verify-source.ps1 -GitleaksImage $gitleaks -SemgrepImage $semgrep -Results backend/target/g5-source
```

Sin `-QueryOsv`, el comando genera localmente los SBOM y la entrada de auditoría. Cada ejecución requiere un directorio de salida nuevo. Los dos SBOM npm incorporan la marca de tiempo y el UUID propios de npm.

## Pendientes de aceptación

- **Historial de secretos.** El workspace carece de metadatos Git. Falta ejecutar Gitleaks sobre todas las referencias de un clon autorizado para verificar que el historial tampoco contiene secretos. El resultado disponible acredita el árbol actual y el JAR.
- **Cobertura de suministro.** Los SBOM y SCA cubren los componentes de aplicación, sus locks y el classpath de Surefire. Sigue pendiente el inventario y análisis de paquetes del sistema operativo de la imagen final y de plugins de build de Maven. No se comprobó un gate en CI.
- **Trazabilidad de la ejecución.** Los intentos y las salidas parciales se conservaron. Los resultados de aceptación son exclusivamente `dependencies-verified` y `source-verified`.

La revisión independiente comprobó la disponibilidad de herramientas, el alcance de los lockfiles y que el Observatorio no forma parte de la imagen de la aplicación. El resultado local no tiene hallazgos altos o críticos abiertos en la cobertura evaluada. **G5 queda verificado para la copia de trabajo y el artefacto local; la revisión histórica sigue pendiente.**
