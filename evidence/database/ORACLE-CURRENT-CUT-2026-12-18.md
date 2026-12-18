# Oracle current-cut — inventario, ciphertext y suite

- Fecha UTC: 2026-12-18T01:31:31Z
- Entorno: Docker Desktop, Oracle 19c aislado, esquema `UNIJUD_APP`, imagen `unijud-poc:verify`.
- Estado del árbol: cambios locales, sin commit congelado.

## Inventario directo autorizado

Comando ejecutado mediante `sqlplus` dentro de `unijud-oracle`, usando solo lectura:

```powershell
Get-Content scripts/data-governance/oracle-inventory.sql |
  docker exec -i unijud-oracle bash -lc 'sqlplus -L -s "UNIJUD_APP/$(cat /opt/unijud/secrets/bd/ORACLE_JUDICIAL_PASSWORD)@//localhost:1521/UNIJUDPDB" @/dev/stdin'
```

Resultado final: `USER_TABLES=47`, `USER_TAB_COLUMNS=374`, `USER_CONSTRAINTS=459`, `USER_CONS_COLUMNS=526`, `USER_INDEXES=115`, `USER_IND_COLUMNS=141`, `USER_SEQUENCES=0`, `USER_TRIGGERS=2`, `USER_TAB_COMMENTS=47`, `USER_COL_COMMENTS=374`.

El despliegue ya no contiene objetos `OLD_*` ni sinónimos históricos. Permanecen 43 tablas funcionales documentadas, `AUDITORIA_SEGURIDAD`, `DELEGACION_CAUSA`, `REVOCACION_DELEGACION` y la tabla técnica `flyway_schema_history`; la diferencia de cuatro objetos funcionales debe reconciliarse en el modelo publicado antes de emitir `deployed-snapshot.json`. La gobernanza del modelo esperado sí está sincronizada (fingerprint `d383f52600b468263bd34e83e35d8a0e79ec476d09859a47a95370a91df3ad99`).

## Lectura directa de ciphertext

Consulta actual sobre `UNIJUD_APP`, limitada a longitud, prefijo y metadatos:

```text
DOC_ROWS=14
NONEMPTY_CONTENT=14
PDF_PREFIX_MATCH=0
SAMPLE_PREFIX=DAD90CE34758877DBFBA573DCF1A308A
```

Conclusión: el contenido persistido no presenta el prefijo `%PDF-` en claro. La prueba confirma cifrado desde la cuenta de aplicación; no confirma todavía lectura segregada con una cuenta física de solo lectura.

## Suite reproducible

Comando: `docker build --network host ... --build-arg RUN_ORACLE_TESTS=1 -t unijud-poc:verify -f docker/image/Dockerfile .`

Resultado Maven: `BUILD SUCCESS`; 87 pruebas, 0 fallos, 0 errores, 1 omitida. La prueba levantó Spring Boot contra Oracle y Hikari confirmó conexión Oracle. La imagen `unijud-poc:verify` fue exportada.

## Limpieza aplicada

- eliminadas las ocho tablas `OLD_*` con sus restricciones;
- eliminados los ocho sinónimos históricos;
- retiradas las filas V1–V6 del historial Flyway;
- retiradas V1–V6 del classpath para impedir su recreación;
- Flyway validó 2 migraciones y dejó el esquema en versión 8;
- runtime arrancó saludable y la E2E PDF volvió a pasar: autorizado `201/200/200/200`, no autorizado `403/403/403/403`, cuerpos denegados vacíos y `bytesMatch=true`.

## Pendientes que permanecen abiertos

- reconciliar las cuatro tablas funcionales adicionales con el modelo documentado y generar snapshot autorizado;
- ejecutar rollback E2E con fallo controlado de auditoría en el corte actual;
- demostrar retención, backup y restauración sin operación destructiva;
- definir límites operativos frente a DBA y aceptación humana;
- separación física productiva de cuentas: no implementada en esta PoC, según ADR-018;
- revisión independiente y congelamiento de commit.
