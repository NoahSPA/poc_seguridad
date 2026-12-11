# G5 · Remediación de glibc y plugins Maven activos

## Cambios

La imagen final conserva la base Temurin Noble fijada por digest. APT actualiza solo los paquetes instalados `libc6`, `libc-bin` y `locales` a `2.39-0ubuntu8.13`. Durante el build se exige esa versión exacta en los tres paquetes. La disponibilidad futura de esa versión depende de su conservación en los repositorios configurados. [Dockerfile](../../docker/image/Dockerfile#L17) · [Aviso Ubuntu sobre CVE-2026-136270](https://ubuntu.com/security/CVE-2026-136270)

Las versiones corregidas se declaran como dependencias de cada plugin Maven. Se preservan las dos ramas mayores de Plexus Utils y se mantienen alineados HttpCore y su módulo de HTTP/2. [POM](../../backend/pom.xml)

| Plugin activo en `clean verify` | Dependencias corregidas |
| --- | --- |
| Clean | Plexus Utils 4.0.3. |
| Compiler | Plexus Utils 4.0.3 y Commons IO 2.14.0. |
| JAR | Plexus Utils 4.0.3, Commons Lang 3.18.0 y Snappy 0.5. |
| Resources | Plexus Utils 3.6.1, Commons IO 2.14.0 y Commons Lang 3.18.0. |
| Spring Boot | Plexus Utils 3.6.1, Commons Lang 3.18.0, HttpClient 5.6.3 y ambos módulos HttpCore 5.4.3. |

[Plexus Utils](https://github.com/advisories/GHSA-6fmv-xxpf-w3cw) · [Commons IO](https://github.com/advisories/GHSA-78wr-2p64-hpwj) · [Commons Lang](https://github.com/advisories/GHSA-j288-q9x7-2f5v) · [Snappy](https://github.com/advisories/GHSA-8wh2-6qhj-h7j9) · [HttpClient](https://github.com/advisories/GHSA-hjcp-jmpx-g3qm) · [HttpCore HTTP/1](https://github.com/advisories/GHSA-hf6x-8p5f-cgmf) · [HttpCore HTTP/2](https://github.com/advisories/GHSA-v3jc-474w-2wm6)

## Build y verificación

El 10 de diciembre de 2026, entre 22:58 y 23:00 UTC, la reconstrucción Docker en Linux amd64 y Maven `clean verify` en Windows finalizaron con código 0. Cada build aprobó 45 pruebas. La única omisión fue el benchmark optativo de G7. La imagen final tiene ID `sha256:065c88b166d7f1289f2a36dcc62979e4f224f6e38db43c972bdf9ccf12e83937`. En la imagen terminada, `dpkg-query` confirmó la versión fijada de los tres paquetes y Java 21.0.13.1+2 arrancó para informar su versión. Su JAR tiene SHA-256 `6c5aa013bb02cfdddb88dbfd33fe14e8450ccf322d3a9022732851457898b34b`, cotejado por el SBOM y Gitleaks. [Resumen de builds](remediacion/build-summary.txt) · [SBOM del JAR](remediacion/dependencies/backend-runtime.cdx.json)

Trivy 0.77.0 volvió a escanear la imagen Linux amd64 sin red a las 23:03 UTC. Usó la base de esquema 2 actualizada a las 19:09 UTC. CVE-2026-136270 desapareció del informe. Quedaron **0 incidencias altas o críticas**, 74 medias y 15 bajas en los 136 paquetes de Ubuntu. El SBOM contiene 137 componentes incluida la distribución. [Resultado Trivy](remediacion/image/trivy-os.json) · [Resumen](remediacion/image/summary.json) · [SBOM del sistema operativo](remediacion/image/image-os.cdx.json)

La resolución Maven confirmó las versiones de la tabla. OSV consultó 690 coordenadas, devolvió 39 coincidencias y 37 avisos únicos; ninguno corresponde a los plugins de `clean verify`, al runtime de la aplicación ni a sus dependencias de test. Permanecen 2 críticos, 17 altos, 13 moderados y 5 bajos únicos en dependencias de `site`, `install` o `deploy`, que quedaron fuera del ciclo ejecutado. [Resolución Maven](remediacion/dependencies/maven-resolution.txt) · [Versiones efectivas activas](remediacion/active-plugin-versions.csv) · [Avisos por plugin](remediacion/plugin-advisories.csv) · [Resultado OSV](remediacion/dependencies/osv-results.json) · [SBOM de plugins](remediacion/dependencies/backend-build-plugins.cdx.json)

Gitleaks detectó el control positivo y registró cero coincidencias en 184 archivos y en el JAR final. Semgrep conservó las dos advertencias de concatenación SQL previamente revisadas. [Gitleaks](remediacion/source/gitleaks.json) · [Semgrep](remediacion/source/semgrep.json) · [Revisión previa](G5-SUMINISTRO.md#análisis-estático)

La revisión independiente comprobó los ámbitos separados de plugins y el pin de Ubuntu. Detectó además `plexus-utils-3.6.0.jar` en la distribución Maven 3.9.12. Se confirmó tanto en Windows como en el constructor Docker y OSV devuelve GHSA-6fmv-xxpf-w3cw para esa coordenada. Su actualización corresponde al toolchain de Maven y queda pendiente, junto con los plugins fuera del ciclo, el historial Git real y la ejecución remota de CI. [Aviso Plexus](https://github.com/advisories/GHSA-6fmv-xxpf-w3cw)

**G5 permanece bloqueado para aceptación integral.** El evaluador local ya no bloquea por Trivy y mantiene el rechazo por los avisos OSV de plugins fuera del ciclo y por el historial Git no disponible. Las reglas del gate se conservaron. [Resultado local del gate](remediacion/gate-local.txt)

## Reproducción

Desde la raíz de la PoC con los escáneres fijados por digest en el informe anterior. Usar directorios de resultados nuevos.

```powershell
.\scripts\start.ps1 -BuildOnly
docker build --progress plain -t unijud-poc:g5-remediated -f docker/image/Dockerfile .
$tools = .\scripts\bootstrap.ps1 -PassThru
$env:JAVA_HOME = $tools.Java
New-Item -ItemType Directory -Force -Path .poc/artifacts | Out-Null
$resolution = Join-Path (Get-Location) '.poc/artifacts/g5-remediated-plugin-resolution.txt'
& (Join-Path $tools.Maven 'bin/mvn.cmd') -B -ntp "-Dmaven.repo.local=$(Join-Path $tools.Cache 'maven')" -f backend/pom.xml org.apache.maven.plugins:maven-dependency-plugin:3.9.0:resolve-plugins "-DoutputFile=$resolution" -DexcludeTransitive=false

$container = docker create unijud-poc:g5-remediated
try { docker cp "${container}:/app/app.jar" .poc/artifacts/g5-remediated-release.jar }
finally { docker rm $container | Out-Null }

$trivy = 'aquasec/trivy@sha256:6c905f47039ccead7e05e9c452b9a880e02d5a410d7eb6b70fa71fd9f7f54a36'
$gitleaks = 'ghcr.io/gitleaks/gitleaks@sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f'
$semgrep = 'semgrep/semgrep@sha256:6b9720fe4840fd9469f9189ce61a8cfa5ff6200c786e7ef5a822c3ec58f880c8'
.\scripts\verify-image.ps1 -Image unijud-poc:g5-remediated -TrivyImage $trivy -Results backend/target/g5-remediacion/image
.\scripts\verify-dependencies.ps1 -PluginResolution $resolution -JarPath .poc/artifacts/g5-remediated-release.jar -Results backend/target/g5-remediacion/dependencies -QueryOsv
.\scripts\verify-source.ps1 -GitleaksImage $gitleaks -SemgrepImage $semgrep -Results backend/target/g5-remediacion/source -JarPath .poc/artifacts/g5-remediated-release.jar
.\scripts\assert-g5.ps1 -Reports backend/target/g5-remediacion
```

La prueba de historial requiere un clon completo y autorizado. El último comando devuelve rechazo mientras falte ese informe o queden avisos bloqueantes.
