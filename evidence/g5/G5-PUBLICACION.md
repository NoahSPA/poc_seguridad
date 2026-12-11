# Publicación e historial Git de UNIJUD

El 11/12/2026 se verificó que `refs/heads/main` en `NoahSPA/poc_seguridad` apunta a `8ab3d67d91b392e38d32efd246704948d5b2616d`. La copia antes de publicar contenía 315 archivos. Gitleaks v8.30.1 terminó sin coincidencias tanto en esa copia como en el historial inicial. La excepción de `.gitleaks.toml` se limita a la regla `generic-api-key`, la ruta del inventario Maven y las filas de huellas SHA-256. [Commit publicado](https://github.com/NoahSPA/poc_seguridad/commit/8ab3d67d91b392e38d32efd246704948d5b2616d)

El análisis histórico se repitió a las 12:40:50 UTC en Windows con Docker Desktop, usando la imagen por digest y un contenedor sin red. El reporte identifica la revisión, tres referencias locales, cero hallazgos y código de salida 0. [Informe Gitleaks](history-main.json)

```powershell
git ls-remote --exit-code origin refs/heads/main
$env:DOCKER_CONTEXT = 'desktop-linux'
$gitleaks = 'ghcr.io/gitleaks/gitleaks@sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f'
.\scripts\verify-history.ps1 -GitleaksImage $gitleaks -Report .poc/g5/history-repeticion.json
```

El resultado cubre el commit inicial y el historial disponible al escanearlo. Los reportes previos de build, SBOM y pruebas conservan sus propias huellas y entornos. El evaluador integral de G5 sigue bloqueado en la evidencia local por los avisos altos de Jetty y Guava del toolchain. [Informe del toolchain](G5-TOOLCHAIN.md)

## GitHub Actions

La ejecución `48784278812` del mismo commit terminó con `failure` a las 12:41:50 UTC. En el paso `Acquire pinned scanners and build final image`, el `mvn -B -ntp clean verify` del Dockerfile terminó con código 1. [Job y log del runner](https://github.com/NoahSPA/poc_seguridad/actions/runs/48784278812/job/149980454174)

| Ejecución Maven del mismo job | Casos | Aprobados | Fallos | Errores | Omitidos |
| --- | ---: | ---: | ---: | ---: | ---: |
| Build inicial con el checkout montado | 55 | 54 | 0 | 0 | 1 |
| Build dentro del Dockerfile | 55 | 53 | 0 | 1 | 1 |

En el Dockerfile, `PublicCaseIntegrationTest.sec026ReturnsUntrustedPublicTextAsJsonAndTheTemplateDoesNotInjectHtml` terminó con `NoSuchFile` al leer `../frontend/src/app/app.html`. La revisión del log explica el fallo de empaquetado en CI. El corte local de SEC-026 conserva su propio resultado. [Evidencia local de SEC-026](../g4/SEC-006-030.md)
