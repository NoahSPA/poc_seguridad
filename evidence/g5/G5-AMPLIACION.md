# G5 · Imagen final, plugins Maven e integración continua

**G5 bloqueado para aceptación.** Se completaron el análisis local de la imagen final y de los plugins, y la implementación del workflow. El evaluador local rechazó los informes por avisos altos o críticos y ausencia del historial del proyecto. No se ejecutó GitHub Actions en un remoto desde este workspace. [Salida del gate](expanded/gate-local.txt)

## Imagen final Linux amd64

El 10 de diciembre de 2026 se reconstruyó `unijud-poc:g5-final` desde el Dockerfile fijado. Docker completó el build. La imagen se ejecuta como UID/GID `10001:10001` y su ID local es `sha256:5ac10a780c1411ced1c8c541e886572d16d2e888655d38f720a76b9c58cf5529`. Su JAR interno tiene SHA-256 `c66a56ac063bf65eb925699739b6fae33b93b35f2440dd57695827c783b48b76`. El SBOM del backend y Gitleaks se ejecutaron sobre ese mismo JAR extraído. [SBOM del JAR](expanded/final/dependencies/backend-runtime.cdx.json) · [Gitleaks](expanded/final/source/gitleaks.json)

Trivy 0.77.0 examinó el archivo local sin red, sin cargar la imagen a ningún registro. La base de vulnerabilidades, esquema 2, se actualizó el 10 de diciembre a las 19:09 UTC. La imagen contiene Ubuntu 24.04 y 136 paquetes de sistema operativo. El SBOM contiene 137 componentes, incluida la distribución. Trivy devolvió 107 incidencias por paquete, 3 altas, 89 medias, 15 bajas y 0 críticas. Las tres altas son **CVE-2026-136270** en `libc-bin`, `libc6` y `locales`, con `2.39-0ubuntu8.12` instalada y `2.39-0ubuntu8.13` disponible según Ubuntu. El uso de un usuario sin privilegios no elimina el hallazgo. [Resultado](expanded/final/image/trivy-os.json) · [Resumen y base](expanded/final/image/summary.json) · [SBOM del sistema operativo](expanded/final/image/image-os.cdx.json) · [Aviso de Ubuntu](https://ubuntu.com/security/CVE-2026-136270)

## Plugins Maven

Maven 3.9.12 resolvió 9 plugins de proyecto y ciclo de vida, con 204 artefactos únicos en el SBOM de plugins, incluidas sus dependencias transitivas. El análisis ampliado consultó 691 coordenadas públicas únicas en OSV, con 48 coincidencias y 40 avisos únicos. El control positivo volvió a devolver ocho avisos. Entre los 40 avisos hay 2 críticos, 19 altos, 14 moderados y 5 bajos. Las coincidencias pertenecen al inventario de plugins. [Resolución Maven](expanded/final/dependencies/maven-resolution.txt) · [SBOM de plugins](expanded/final/dependencies/backend-build-plugins.cdx.json) · [OSV](expanded/final/dependencies/osv-results.json) · [Referencia de resolución](https://maven.apache.org/plugins-archives/maven-dependency-plugin-3.9.0/resolve-plugins-mojo.html)

| Alcance | Hallazgo abierto |
| --- | --- |
| Plugins ejecutados en `clean verify` | Cuatro avisos altos únicos en Commons IO, Plexus Utils, HttpCore y HttpCore HTTP/2, asociados con compiler, resources, clean, jar y Spring Boot. Mantienen el bloqueo hasta revisar las versiones corregidas y repetir el build. |
| Plugins resueltos fuera de `clean verify` | Los dos críticos aparecen bajo `maven-site-plugin`; ese objetivo no se ejecutó en el build de la imagen, y las coincidencias no se atribuyen a las bibliotecas del runtime. Los resultados incluyen también `install` y `deploy` como ámbitos de build distintos. |

La pertenencia a un plugin indica el alcance del hallazgo en la cadena de suministro. No se determinó la alcanzabilidad de cada ruta vulnerable. [Correspondencia aviso–plugin](expanded/plugin-advisories.csv) · [SBOM del runtime](expanded/final/dependencies/backend-runtime.cdx.json)

## CI e historial

Se añadió un workflow de GitHub Actions porque no había una definición CI previa en el workspace. Obtiene historial completo, mantiene permisos de solo lectura y fija acciones y escáneres por digest o SHA. Genera SBOM y SCA, ejecuta SAST y Gitleaks sin red, verifica el historial aportado por el checkout, analiza el sistema operativo de la imagen y conserva solo reportes. El evaluador comprueba informes, exige que el SBOM y el escaneo de secretos correspondan al mismo JAR y bloquea ante avisos altos o críticos abiertos y secretos. El YAML, las referencias por SHA y los fragmentos Bash se validaron localmente. El evaluador se ejecutó con los informes reales y rechazó el corte con los motivos esperados. [Workflow](../../.github/workflows/g5.yml) · [Evaluador](../../scripts/assert-g5.ps1) · [Rechazo local](expanded/gate-local.txt)

La revisión independiente confirmó que el workspace no tiene `.git` y que no hay clon candidato en las rutas locales de CAPJ y worktrees revisadas. Para validar el mecanismo se creó un repositorio descartable: una clave sintética se incluyó en un commit y se retiró en el siguiente. Gitleaks devolvió código 1 y localizó el commit anterior. En la copia actual de la PoC analizó 184 archivos y el JAR final sin coincidencias. El historial del proyecto y la ejecución del workflow en un remoto siguen pendientes. [Script de historial](../../scripts/verify-history.ps1) · [Control positivo histórico](expanded/history-fixture.json) · [Gitleaks del árbol y el JAR](expanded/final/source/gitleaks.json)

## Reproducción local

```powershell
docker build --progress plain -t unijud-poc:g5-final -f docker/image/Dockerfile .
$trivy = 'aquasec/trivy@sha256:6c905f47039ccead7e05e9c452b9a880e02d5a410d7eb6b70fa71fd9f7f54a36'
docker pull $trivy
.\scripts\verify-image.ps1 -Image unijud-poc:g5-final -TrivyImage $trivy -Results backend/target/g5-expanded/image

$tools = .\scripts\bootstrap.ps1 -PassThru
$env:JAVA_HOME = $tools.Java
$resolution = Join-Path (Get-Location) 'backend/target/g5-maven-resolution.txt'
& (Join-Path $tools.Maven 'bin/mvn.cmd') -B -ntp "-Dmaven.repo.local=$(Join-Path $tools.Cache 'maven')" -f backend/pom.xml org.apache.maven.plugins:maven-dependency-plugin:3.9.0:resolve-plugins "-DoutputFile=$resolution" -DexcludeTransitive=false

New-Item -ItemType Directory -Force -Path .poc/artifacts | Out-Null
$container = docker create unijud-poc:g5-final
try { docker cp "${container}:/app/app.jar" .poc/artifacts/g5-final-release.jar }
finally { docker rm $container | Out-Null }
.\scripts\verify-dependencies.ps1 -PluginResolution $resolution -JarPath .poc/artifacts/g5-final-release.jar -Results backend/target/g5-expanded/dependencies -QueryOsv

$gitleaks = 'ghcr.io/gitleaks/gitleaks@sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f'
$semgrep = 'semgrep/semgrep@sha256:6b9720fe4840fd9469f9189ce61a8cfa5ff6200c786e7ef5a822c3ec58f880c8'
docker pull $gitleaks
docker pull $semgrep
.\scripts\verify-source.ps1 -GitleaksImage $gitleaks -SemgrepImage $semgrep -JarPath .poc/artifacts/g5-final-release.jar -Results backend/target/g5-expanded/source
# Ejecutar únicamente dentro de un clon completo y autorizado.
.\scripts\verify-history.ps1 -GitleaksImage $gitleaks -Report backend/target/g5-expanded/history.json
.\scripts\assert-g5.ps1 -Reports backend/target/g5-expanded
```

La resolución local del classpath de pruebas usa los reportes de `scripts/start.ps1 -BuildOnly`. Los directorios de salida deben ser nuevos. Para cerrar el gate quedan la corrección de glibc, la remediación o evaluación documentada de avisos de build, el escaneo del historial real y una ejecución de CI en el repositorio autorizado.
