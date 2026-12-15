# Contrato Transit y transporte Java

Ejecuciones del 14 de diciembre de 2026, hora de Santiago. Ventana UTC del 15 de diciembre de 2026, de 00:17:15 a 00:20:03. Base Git `43c74b8dfd9f0c81fc44c44616fecc92356517bc` con cambios locales.

## CR-T02 · Contrato real y separación de aplicación y rewrap

Se ejecutó `& infra/crypto-poc/scripts/test-transit-contract.ps1`. Código de salida 0. El CLI y el servidor usaron OpenBao 2.7.3, revisión `0439ef5812538733afb277b4445a54706edc1db7`, imagen `quay.io/openbao/openbao@sha256:ba4b133eb9586630024e71a617e66f37f29cc3534cdd46a6233e098ceded8dc9`. El contenedor desechable usó red `none`, loopback HTTPS, una CA efímera verificada, raíz de contenedor de solo lectura y tmpfs. El rol de prueba recibió un token de dos minutos sin política default.

```text
auto_rotate_period=0 (entero JSON)
latest_version=2 (entero JSON)
name=contract-probe (cadena JSON)
request.supports_key_version=true
datakey.data.fields=ciphertext,key_version,plaintext
request.explicit_version=1 latest=2 response.key_version=1 wrapper_version=1 dek_bits=256 decrypt=PASS
app.rotate=403 app.export=403 app.delete=403 app.key_config=403 app.token_create=403 app.other_alias=403
rewrap.wrapper_version=2 dek_unchanged=PASS rewrap.decrypt=DENIED rewrap.datakey=DENIED
```

La [referencia publicada de Transit 2.7.x](https://openbao.org/docs/api/secret/transit/#generate-data-key) incluye un ejemplo de respuesta sin `key_version` y omite ese parámetro de la lista de datakey. El motor fijado aceptó la versión explícita y devolvió `key_version` como entero. El adaptador requiere el campo en datakey para este motor, comprueba el entero y valida el wrapper contra la versión solicitada. La prueba usa un alias creado durante la ejecución y no sirve de evidencia para las ACL, identidad, transacciones o recuperación de la instancia original.

## CR-T04, CR-T06, CR-T08 · Java

Comando `mvn -s <settings-temporal> -o -f backend/pom.xml -Dmaven.repo.local=.tools/cache/maven -Dtest=OpenBaoTransitContractTest,OpenBaoTransitTransportTest,TransitEnvelopeTest test`. Windows x64, Temurin 25.0.5.1+2, Maven 3.9.16 y Surefire 3.5.6. El perfil temporal solo identifica el repositorio Central con el ID del artefacto ArchUnit en caché, `central-8fac3ebd6edbaca3c794783fa38088af0aa128e7`. El sandbox impedía el socket loopback interno de Java. Se repitió con autorización para loopback y Maven permaneció en modo offline.

| Prueba | Escenarios | Resultado |
|---|---|---|
| `OpenBaoTransitContractTest` | Versión explícita, ausencia y duplicados, tipos estrictos, desbordamiento, wrapper malformado, DEK inválida y estados HTTP | 5 PASS |
| `TransitEnvelopeTest` | Vector conocido GCM, DEK nueva, nonce, manipulación de ciphertext y AAD, sustitución de DEK, límites e historial | 6 PASS |
| `OpenBaoTransitTransportTest` | Servidor HTTPS de prueba, hostname incorrecto, token ausente y reemplazado, 403, política de KEK, exceso de 64 KiB, timeout, backoff, JFR sanitizado y rechazo de trazas HTTP/TLS | 2 PASS |

Maven terminó a las 00:17:35 UTC con salida 0, 13 pruebas, 0 fallos, 0 errores y 0 omitidas. Reportes generados en `backend/target/surefire-reports/TEST-cl.unijud.poc.shareds.cryptography.transit.*.xml`. El stub HTTP utilizó certificados y credenciales sintéticos.

El evento JFR `cl.unijud.OpenBaoRequest` mide duración y expone operación, resultado categórico y backoff sin stack trace. El 403 de Transit puede representar un token inválido/vencido o una denegación de ACL. La categoría `IDENTITY_OR_POLICY` conserva la ambigüedad sin añadir ACL para discriminarla. La observación del evento en la prueba no mide disponibilidad ni latencia productiva.

El adaptador rechaza `jdk.httpclient.HttpClient.log` y `javax.net.debug` cuando están configurados en los argumentos de arranque o en las propiedades efectivas al construirlo. Este control depende del arranque controlado de la JVM. Instrumentación con privilegios, agentes, trazas externas, volcados y copias internas de cadenas o de buffers pueden acceder a secretos del proceso. La limpieza explícita de arreglos reduce su tiempo de retención y la JVM conserva copias fuera del control de la aplicación.

## CR-T02-JAVA · Java contra OpenBao 2.7.3 por TLS

Se compiló `OpenBaoTransitLiveProbe` con Temurin 25.0.5.1+2 contra `backend/target/classes`. El comando `& infra/crypto-poc/scripts/test-transit-java.ps1` terminó con código 0, entre 00:19:56 y 00:20:03 UTC. La prueba creó un OpenBao de la misma imagen fijada con red `none` y un contenedor Java con la imagen local identificada por `sha256:26b85da2e35c3360ecc28edd6ed107cd2774a3ef4e89678c28f70265565befc1`. Ambos compartieron solamente el loopback del contenedor OpenBao. Se montaron las clases recién compiladas y las bibliotecas Jackson en modo solo lectura. Las dos identidades restringidas caducaban en dos minutos y sus archivos se crearon en tmpfs.

```text
java.metadata=PASS java.version_explicit=PASS java.unwrap=PASS java.rewrap=PASS
```

El cliente comprobó el identificador de clúster sobre TLS, validó los metadatos de la KEK v2, pidió una DEK envuelta con la v1, la desenvolvió y solicitó el rewrap a v2 con la identidad de mantenimiento. La DEK recuperada de ambas versiones fue idéntica. Queda pendiente el flujo con Oracle y la instancia original.

## Huellas SHA-256

| Archivo | SHA-256 |
|---|---|
| `test-transit-contract.ps1` | `649fbce53563d7a0c73601f8d231ca8cfe84b81e5a527703a0bcf69b57229722` |
| `test-transit-java.ps1` | `d23f417ee048a8dc5ed61cb98ba7d324628bf065c30e5579bf82512446ef9091` |
| `OpenBaoTransit.java` | `f3c22b814b631e56667f4e8720b44045b0822efc47d7dac3e4c04dbc63395062` |
| `TransitEnvelope.java` | `2f5b9ec4acbd7a20ffd09fb8159f130f929a8cfcd8054555d77c1951a45fe536` |
| `TransitPayload.java` | `6265ec672e7e6c57560166fcafc6198ee1bc800ceddbff38d8cdfa047b4f796` |
| `OpenBaoTransitContractTest.java` | `1c8f885b38345b23a804f408e5a8fd2e81eecbb1d025fa0f98d9993948436ced` |
| `OpenBaoTransitLiveProbe.java` | `39a4523e7555c7db372f3b0bdcd0c4f008499ed0883c1df8df1a183f4d9b59b8` |
| `OpenBaoTransitTransportTest.java` | `a398d18d257371d954b426611f13e692bcb49798672665c229af93ce4b495afa` |
| `TransitEnvelopeTest.java` | `1d766f3bea6c041e1e7ca22c7ebad2fb77bb91550c8ad493af60bc9ac36c8764` |
