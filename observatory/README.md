# Observatorio UNIJUD

Portal estático para leer la arquitectura, la evidencia y los huecos de la PoC. No arranca la aplicación, no abre puertos de la PoC y no ejecuta sus pruebas.

Regenerar el observatorio solo vuelve a leer el catálogo y los reportes ya existentes.

## Requisitos

Node.js 20 o superior. La primera vez, dentro de `observatory/`, ejecuta `npm ci` para instalar Tailwind CSS, Lucide y Apache ECharts. El build los deja dentro de `dist/`. El navegador no los pide a internet. En Windows:

```powershell
.\observatory\scripts\observatory.ps1 build
.\observatory\scripts\observatory.ps1 validate
.\observatory\scripts\observatory.ps1 test
.\observatory\scripts\observatory.ps1 serve
```

Desde `observatory/`:

```text
npm run build
npm run validate
npm test
npm run update
npm run serve
npm run export
```

`serve` escucha solo en `127.0.0.1:4173` y envía una política de contenido restrictiva. `index.html` también puede abrirse como archivo. Esa copia directa no recibe la cabecera CSP, porque una política `script-src 'self'` impide los scripts en `file://`.

`export` copia `dist/` a `observatory/export/unijud-observatory`. El script de PowerShell además comprime esa carpeta.

## Qué hace cada comando

| Comando | Efecto |
| --- | --- |
| `build` | Valida el catálogo, calcula gates y madurez, escribe `dist/`. |
| `validate` | Misma evaluación, sin escribir el portal. Falla si hay secretos, promedio o referencias rotas. |
| `test` | Pruebas del motor. No llama a Maven. |
| `update` | Lista rutas no citadas, archiva un snapshot y regenera. No ejecuta la PoC. |
| `serve` | Sirve `dist/` en loopback. |
| `export` | Carpeta portable y, en PowerShell, ZIP. |

`node_modules/`, `dist/`, `export/`, `history/` y `.cache/` no se versionan. Se reconstruyen. El sitio exportado no necesita `node_modules`.

## Datos

`data/` es la fuente curada. Cada entidad declara procedencia: `extraido`, `declarado`, `inferido`, `pendiente_validacion` o `sin_evidencia`. Lo inferido no aprueba un gate ni un nivel de madurez.

Los indicadores del tablero salen de `scripts/lib/evaluate.mjs`. No hay una segunda copia manual de los porcentajes.

## Límites de esta versión

- El catálogo identifica el commit publicado y escaneado. Los resultados previos conservan sus hashes y fechas de ejecución.
- Las horas del catálogo y del portal están en UTC-3 fijo (`-03:00`).
- El estado de cada SEC sigue saliendo de los documentos. `node scripts/import-surefire.mjs` añade la columna XML y solo la ata si el método empieza por ese identificador. No copia volcados ni propiedades.
- Se evaluaron 21 identificadores exactos de ASVS 5.0.0 en la PoC, incluidos cuatro de cookies. Las referencias por capítulo siguen pendientes de desglosar.
- Se incorporaron SBOM y reportes SAST, SCA y de secretos. DAST sigue pendiente. Los avisos altos del toolchain mantienen fallido el gate integral G5.
- El modo presentación se imprime con el diálogo del navegador. No hay un generador PDF aparte.

## Levantamiento

La sección Levantamiento pinta `data/guides.json`. La narración está en `docs/operations/GUIA-RAPIDA.md`: Docker, frontend, backend, tablas y observatorio. `$unijud-guia-rapida` actualiza las dos piezas cuando cambia el arranque.

## Mantenerlo

1. Corrige el JSON de `data/` o agrega una entidad con `id`, `provenance` y `source`.
2. Si una regla nueva debe poder aprobar un gate, añádela en `evaluate.mjs` y cubrela en `tests/rules.test.mjs`.
3. Ejecuta `validate` y `test` antes de `build`.
4. No pegues secretos, cookies ni contenido reservado en el catálogo.
5. No marques un caso obligatorio como `NO APLICABLE`.

El contrato común está en `schemas/entity.schema.json`. El validador no lo descarga.


## Arranque administrado

Desde la raíz, ejecuta `.\observatory\start.ps1 -Mode Local` o `.\observatory\start.ps1 -Mode Docker`. En Local, el lanzador usa Node 24.24.0 con npm e instala desde el lockfile y escucha en `http://127.0.0.1:4173/`. En Docker el puerto 4173 queda publicado en las interfaces del host para abrirlo desde otro equipo. Cambia el puerto publicado con `OBSERVATORY_PORT`. Detén desde la raíz con `.\stop.ps1 -Mode Local -Component Observatory` o cambia el modo a Docker. Logs en la consola local y `.poc/runtime/`, o desde la raíz con `docker --context desktop-linux compose -f docker/compose/ui.yaml logs observatory`.

Los builds locales buscan el reporte G5 en la ruta definida por `data/supply-scope.json` y el índice criptográfico en `evidence/crypto/evidence-index.json`. Para cambiar la raíz de esos índices, configura `OBSERVATORY_EVIDENCE_DIR` con una ruta absoluta antes del build. La imagen compila el catálogo curado e incluye `docs/auditoria-seguridad/data` para el dictamen. Los índices de evidencia ausentes se muestran como ausencia. [Guía Rápida](../docs/operations/GUIA-RAPIDA.md#8-observatorio-independiente)
