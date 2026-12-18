# Evidencia: backend preparado para UUID textual

- Fecha UTC: 2026-12-18
- Alcance: backend y compilación Docker
- Estado: VERIFICADO para compilación; Oracle PENDIENTE

## Comando

```text
docker build -f docker/image/Dockerfile -t unijud-poc:uuid-backend .
```

## Resultado

El comando terminó con código `0` y generó la imagen
`unijud-poc:uuid-backend`.

Maven compiló 56 fuentes principales y 17 fuentes de prueba. El modo por
defecto de este Dockerfile omite la ejecución de tests y solo verifica su
compilación; no se presenta este resultado como evidencia E2E ni como
verificación de Oracle.

## Cambios verificados

- PK/FK y referencias de catálogo del modelo usan `String`.
- Las consultas JDBC leen identificadores con `getString`.
- Los IDs nuevos usan UUID canónico RFC 4122 v4.
- Se retiraron las conversiones hexadecimales de 32 caracteres y `HEXTORAW`
  del flujo de documentos.
- `byte[]` permanece reservado para ciphertext, blobs cifrados, nonces y
  hashes.
- La imagen no ejecutó migraciones ni modificó Oracle.

## Pendiente

La migración física `RAW(16)` → `VARCHAR2(36)` y la ejecución de la suite
Oracle deben realizarse primero sobre `UNIJUD_BACKUP`. Hasta entonces no se
declara operativo el runtime contra el esquema actual.
