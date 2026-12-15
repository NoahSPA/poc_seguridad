# T11 · Reejecución local de G5

**G5 FALLIDO.** El evaluador salió con código `1` por dos avisos altos de Jetty en Maven Site. El cambio de aprovisionamiento pasó el reescaneo y la repetición en Oracle. El aviso histórico de Guava sigue activo para la versión anterior y quedó fuera del rango aplicable a la distribución Maven inventariada en esta ejecución. [Salida del evaluador](reejecucion-2026-12-11/gate.json)

## Revisión del aprovisionamiento Oracle

La advertencia `scripts.unijud.java.string-built-sql` señalaba la concatenación del identificador en `AuditProvisioning.ensureSynonym`. Sus llamadas privadas solo pasaban los nombres fijos `evento_auditoria`, `delegacion_causa` y `revocacion_delegacion`. La revisión clasificó la alerta anterior como falso positivo de inyección y sustituyó la concatenación por tres sentencias DDL completas y constantes, ejecutadas por las dos cuentas configuradas. Las reglas Semgrep y el evaluador se conservaron.

El primer ensayo de la refactorización mostró que la causa más profunda del error de Oracle ya no se reconocía como `SQLException`. El corte final consulta el código `955` de la excepción JDBC recibida directamente por Spring y propaga los demás errores. Entre 19:20:36 y 19:20:44 UTC se ejecutó `--provision-audit` desde la imagen final sobre el PDB sintético `UNIJUDG1`. Salió con código `0` y el catálogo de Oracle confirmó los seis sinónimos privados dirigidos a las tablas previstas de `AUDIT_OWNER`. Se cerró el PDB de prueba al terminar. [Resultado Oracle](reejecucion-2026-12-11/final-oracle.json)

## Vigencia de los avisos

| Aviso | Coordenada comprobada y alcance | Resultado |
| --- | --- | --- |
| `GHSA-355h-qmc2-wpwf` | `org.eclipse.jetty:jetty-http` `9.4.58.v20250814`, resuelto por Maven Site `3.22.0`. | Alto y activo. La rama 9.4 indica `9.4.60` como primera versión parcheada. [Aviso](https://github.com/advisories/GHSA-355h-qmc2-wpwf) |
| `GHSA-2fvj-hgj9-j2gr` | `org.eclipse.jetty:jetty-security` `9.4.58.v20250814`, resuelto por Maven Site `3.22.0`. | Alto y activo. La rama 9.4 indica `9.4.63` como versión parcheada. [Aviso](https://github.com/advisories/GHSA-2fvj-hgj9-j2gr) |
| `GHSA-xxph-c9ww-hj94` | Maven `3.9.16` llevaba Guava `33.6.0-jre`. La etapa Maven `3.10.3` extraída de Docker lleva `33.8.0-jre`. | OSV devolvió el aviso para `33.6.0-jre` y cero avisos para `33.8.0-jre`. El SBOM del JAR de ejecución registra cero componentes Jetty y Guava. [Aviso](https://github.com/advisories/GHSA-xxph-c9ww-hj94) · [Comparación OSV](reejecucion-2026-12-11/advisory-comparison.json) · [Distribución Maven](reejecucion-2026-12-11/toolchain.json) |

El inventario de plugins contiene también dos avisos moderados de Jetty. Se conserva la decisión registrada en el plan sobre el alcance de remediación de Maven. El gate integral sigue aplicando su criterio para avisos altos. [Resolución de plugins](reejecucion-2026-12-11/dependencies/maven-resolution.txt) · [Resultados OSV](reejecucion-2026-12-11/dependencies/osv-results.json)

## Reejecución del gate

11 de diciembre de 2026, de 19:14:59 a 19:22:03 UTC. Windows 11 x64, PowerShell 7.7.0, Docker Desktop 29.7.2 Linux amd64, Node.js 24.24.0, Temurin 21.0.13.1+2 y Maven 3.10.3. Base Git `43c74b8dfd9f0c81fc44c44616fecc92356517bc` y manifiesto de 341 archivos con SHA-256 `dce441bfc90879d93ca775753be873b0f83db2ca5a55765a276da8833e8c8027`. Imagen final `sha256:4fed3250c757a168a29485774b82163248bbd974b1d1607e4ce67ed4c949b613`, JAR SHA-256 `648bb9461e8947a009259ca4678cb5374625d93785bf01318a24eb39a2c803ed`. [Manifiesto](reejecucion-2026-12-11/final-source.sha256) · [Artefacto](reejecucion-2026-12-11/final-artifact.json)

| Comprobación | Resultado |
| --- | --- |
| Build Docker y Maven `clean verify` | Cada build terminó con salida `0`, 74 casos, 73 aprobados, cero fallos y errores, y un benchmark condicionado omitido. |
| CycloneDX y OSV | SBOM de ejecución, pruebas, frontend, Observatorio, plugins y distribución Maven. OSV consultó 697 coordenadas y devolvió ocho avisos para la coordenada de control. Los únicos avisos del inventario fueron dos altos y dos moderados de Jetty. |
| Semgrep 1.188.0 | 49 archivos analizados. Quedaron las dos advertencias acotadas de `ReservedDocumentStore`, ya revisadas por ruta, línea y huella en `assert-g5.ps1`. El evaluador no generó un bloqueo de SAST. [Informe](reejecucion-2026-12-11/source/semgrep.json) |
| Gitleaks 8.30.1 | El control sintético se detectó. Cero hallazgos en 240 archivos, en el JAR inventariado y en cinco referencias Git locales. [Fuente y JAR](reejecucion-2026-12-11/source/gitleaks.json) · [Historial](reejecucion-2026-12-11/history.json) |
| Trivy por digest | 137 componentes de Ubuntu 24.04, 76 avisos medios, 15 bajos y cero altos o críticos. El análisis final se ejecutó sin red sobre la imagen identificada. Usó la base v2 de `2026-12-11T13:30:51Z`, descargada a las 19:20:25 UTC para esta corrida. [Resumen](reejecucion-2026-12-11/image/summary.json) · [Informe](reejecucion-2026-12-11/image/trivy-os.json) |

Se siguieron los pasos de `.github/workflows/g5.yml` en una copia local. Se usó `docker build -f docker/image/Dockerfile`, `mvn clean verify` y `mvn org.apache.maven.plugins:maven-dependency-plugin:3.9.0:resolve-plugins -DexcludeTransitive=false`. Los informes provienen de `verify-dependencies.ps1`, `verify-source.ps1`, `verify-history.ps1` y el análisis Trivy equivalente a `verify-image.ps1` con la base de la misma corrida. `assert-g5.ps1 -Reports <directorio>` evaluó sus informes juntos. La ejecución remota previa conserva su propio estado y revisión. Falta revisión independiente del corte. [CI histórico](G5-SEC026.md)
