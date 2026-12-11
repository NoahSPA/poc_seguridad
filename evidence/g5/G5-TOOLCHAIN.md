# G5 · Distribución Maven y plugins fuera de clean verify

## Cambios

- Windows y el constructor Docker usan **Maven 3.9.16**. El ZIP de Windows se comprueba con el SHA-512 de Maven Central y Docker usa un digest fijo. Los **52 JAR** de `lib` y `boot` coinciden por SHA-256 en ambas distribuciones. La distribución incorpora **Plexus Utils 3.6.1**, que corrige GHSA-6fmv-xxpf-w3cw para la rama 3.x. [Huella de los JAR](toolchain/maven-builder-sha256.csv) · [Dependencias de Maven 3.9.16](https://maven.apache.org/ref/3.9.16/apache-maven/dependencies.html) · [Aviso Plexus Utils](https://github.com/advisories/GHSA-6fmv-xxpf-w3cw)
- `install` y `deploy` conservan sus versiones de plugin y usan **Plexus Utils 4.0.3** en sus classloaders de build. `site` pasa de 3.12.1 a **3.22.0** y fija **Commons BeanUtils 1.11.0** y **jsoup 1.23.2**. [POM](../../backend/pom.xml) · [Aviso BeanUtils](https://github.com/advisories/GHSA-wxr5-93ph-8wr9) · [Aviso jsoup](https://github.com/advisories/GHSA-65r4-943x-97jj)
- El workflow incorpora un SBOM separado para la distribución Maven del constructor. El evaluador exige ese inventario además del de plugins y mantiene el bloqueo por avisos altos, críticos o pendientes de clasificar. [Workflow](../../.github/workflows/g5.yml) · [Evaluador](../../scripts/assert-g5.ps1)

## Jetty en Site

Maven Central publicó Site 3.22.0 como última versión estable 3.x comprobada en este corte. Su vista previa HTTP depende de Jetty `9.4.58.v20250814`, la última versión 9.4 publicada allí. El reemplazo de Jetty por el servidor HTTP del JDK está integrado en el proyecto upstream, pero Site 3.23.0 aún no estaba publicado en Central. Se mantiene Jetty en el inventario y el gate conserva sus avisos. La comprobación funcional de Site ejecuta la generación estática `site`. [Dependencias de Site](https://maven.apache.org/plugins-archives/maven-site-plugin-3.22.0/dependencies.html) · [Plan de publicación upstream](https://github.com/apache/maven/issues/13085)

## Build y escaneos del 10 de diciembre de 2026

- El build Docker terminó a las 23:11 UTC con **45 pruebas aprobadas**, cero fallos y el benchmark optativo de G7 omitido. Windows obtuvo la misma cuenta de pruebas y ejecutó `install` y `deploy` con un destino `file://` aislado. La generación de Site en línea quedó esperando durante los informes de dependencias y se interrumpió. Maven terminó la generación offline con `BUILD SUCCESS` y produjo `backend/target/site/index.html` con SHA-256 `eead7afabe8668e3024723cefb56405d47486d4b9fc033aded2556560df5071d`. Los informes offline avisaron de POM auxiliares ausentes de la caché. La comprobación de Site se limita a generación estática. [Resumen de fases](toolchain/build-summary.txt)
- La imagen final Linux amd64 tiene ID `sha256:368d45f7f2765bd915a4c8788bb3b7ba8f9a56fe88c2281ce271576427e95ed8`. Trivy registró **0 altas o críticas**, 74 medias y 15 bajas en Ubuntu. Se conservaron el SBOM y la fecha de su base de datos. [Trivy](toolchain/image/summary.json) · [SBOM del sistema operativo](toolchain/image/image-os.cdx.json)
- El JAR extraído de esa imagen tiene SHA-256 `6880e83671e9d154ad51c44298ca4c18b1c650f86eecad5f7a37ea5cfeb1f8be`. Gitleaks detectó su control positivo y registró cero coincidencias en el árbol y el JAR final. Semgrep mantuvo las dos advertencias SQL ya revisadas, sin nuevos hallazgos. [SBOM del JAR](toolchain/dependencies/backend-runtime.cdx.json) · [Gitleaks](toolchain/source/gitleaks.json) · [Semgrep](toolchain/source/semgrep.json)
- OSV consultó **687 coordenadas**. Devolvió cinco avisos activos únicos, todos en Site o la distribución Maven. `install` y `deploy` quedaron sin avisos en su resolución. Los avisos de BeanUtils, jsoup y Plexus tratados en este corte dejaron de aparecer. [SBOM de plugins](toolchain/dependencies/backend-build-plugins.cdx.json) · [SBOM de Maven](toolchain/dependencies/maven-distribution.cdx.json) · [OSV](toolchain/dependencies/osv-results.json) · [Avisos por alcance](toolchain/advisories-by-scope.csv)

## Bloqueos restantes

| Alcance | Avisos |
| --- | --- |
| Site 3.22.0 | Dos altos en Jetty 9.4.58, GHSA-355h-qmc2-wpwf y GHSA-2fvj-hgj9-j2gr, y dos moderados. Queda pendiente una versión publicada de Site con una alternativa mantenida a Jetty 9. |
| Distribución oficial Maven 3.9.16 | Un alto en Guava 33.6.0-jre, GHSA-xxph-c9ww-hj94. El ZIP y el constructor se conservan como artefactos oficiales fijados, sin sustituir bibliotecas internas. |
| Historial y CI | El workspace sigue sin metadatos Git. Se validaron la sintaxis del workflow y el rechazo local del evaluador con los informes reales. Quedan pendientes la ejecución en un runner remoto y el historial del clon real. |

**G5 permanece bloqueado para aceptación.** El evaluador local rechazó los tres avisos altos de OSV y la falta del informe histórico. La resolución inventaría los plugins del proyecto. El generador de informes que Site selecciona por defecto y el plugin auxiliar que produce el inventario requieren cobertura aparte de sus classloaders. La revisión independiente comprobó los pins de Maven y el alcance de los cambios de plugins. [Salida del evaluador](toolchain/gate-local.txt) · [Aviso Guava](https://github.com/advisories/GHSA-xxph-c9ww-hj94)

## Reproducción

Usar los comandos y los digests de [la remediación anterior](G5-REMEDIACION.md#reproducción), con la imagen `unijud-poc:g5-toolchain-final` y un directorio de resultados nuevo. El bootstrap instala Maven 3.9.16 y el script de inventario toma su distribución de Windows automáticamente. En Linux se indica `-MavenDistribution` con las carpetas `lib` y `boot` del constructor. La resolución de plugins se ejecuta con `dependency:resolve-plugins`. Para comprobar Deploy en local usar `-DaltDeploymentRepository=g5-local::file:///ruta/aislada`; para generar el sitio sin resolución remota usar `mvn -o -f backend/pom.xml org.apache.maven.plugins:maven-site-plugin:3.22.0:site`. [Script de inventario](../../scripts/verify-dependencies.ps1)
