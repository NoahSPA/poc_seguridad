# MEAS-ENCRYPT · ejecución local

Estado: **MEDIDO**. El p95 publicado es el de esta corrida. No reemplaza el descifrado de los lotes con pool.

## Prueba

`EnvelopeCryptoMeasurementTest`. Datos sintéticos de 1 MiB, AES-256-GCM local, 20 calentamientos y 100 muestras. No mide Oracle, OpenBao, HTTP ni autorización.

## Comando

```powershell
mvn -B -ntp -o -s .tools/unijud-crypto-offline-settings.xml -f backend/pom.xml -Dtest=EnvelopeCryptoMeasurementTest -Dpoc.crypto.measurement=true -Dpoc.crypto.measurement.output=../evidence/g7/envelope-aes-gcm.json test
```

Herramientas: Java 25.0.5.1 en `.tools/jdk-25.0.5.1+2` y Maven 3.9.16.

## Resultado

- Fin: 2026-12-17T17:17:16Z.
- Entorno: Windows, árbol `39addf5` con cambios locales sin commit.
- Salida: 0. Surefire: 1 prueba, 0 fallos, 0 errores, 0 omitidas.
- Artefacto: `evidence/g7/envelope-aes-gcm.json`.

| Etapa | p50 | p95 | p99 |
| --- | --- | --- | --- |
| Cifrado | 11,219 ms | 12,636 ms | 14,617 ms |
| Descifrado | 11,094 ms | 11,742 ms | 12,353 ms |

## Observatorio

`MEAS-ENCRYPT` toma el p95 de cifrado, 12,636 ms, con procedencia `extraido`. Ese valor sube la criptografía. Autenticación, integridad, frontend, logs y mantenibilidad no usan esta cifra: su nivel 4 sigue en `MEAS-CPU`, que no tiene valor.
