# Verificador de contrato de API

## Comando
Desde la raíz:

```
pwsh -NoProfile -ExecutionPolicy Bypass -File scripts/verify-api-contract.ps1
```

Usa el JDK y el Maven de `.tools`. Ejecuta `ApiRouteNormalizerTest`, `ApiContractComparatorTest` y `ApiContractDiscoveryTest` con `-Dunijud.api.contract.fail=true`.

## Salidas
`evidence/api-security/openapi.json`, `runtime.json`, `contract-report.json` y `run.json`.

## Lectura
`error` mayor que cero deja el proceso en fallo. `INFO` cubre una ausencia `HISTORICO` o `CONDICIONAL`. `PENDIENTE` y `BLOQUEADO` copian el estado del inventario. El comando no llama a Oracle ni a servicios externos y no demuestra por sí solo BFLA, BOLA, expiración ni revocación.

## Pruebas de autorización ya existentes
`mvn -B -ntp -f backend/pom.xml test` sigue siendo la suite. `scripts/negative-matrix.ps1` es la matriz negativa contra el entorno aislado. Esas corridas no se relanzaron en este corte.
