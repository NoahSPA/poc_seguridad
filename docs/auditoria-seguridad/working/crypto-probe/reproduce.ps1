$ErrorActionPreference = 'Stop'
# Propósito: repetir evidencia aislada. Detalle: compila fuentes actuales, sin tocar target. Observación: KEK efímera, sin BD ni red.
$probe = 'docs/auditoria-seguridad/working/crypto-probe'
& '.tools/jdk-25.0.5.1+2/bin/javac.exe' -cp '.tools/cache/maven/org/springframework/spring-context/7.0.11/spring-context-7.0.11.jar' -d "$probe/classes" backend/src/main/java/cl/unijud/poc/shareds/cryptography/KeyProvider.java backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvelopeCrypto.java backend/src/main/java/cl/unijud/poc/shareds/cryptography/ReservadoOperativo.java "$probe/EnvelopeBindingProbe.java"
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
& '.tools/jdk-25.0.5.1+2/bin/java.exe' -cp "$probe/classes" cl.unijud.poc.shareds.cryptography.EnvelopeBindingProbe
if ($LASTEXITCODE -ne 0) { throw 'Probe failed' }
