# Mantenimiento del gobierno de datos

## Qué ejecutar

Desde la raíz del repositorio:

```powershell
pwsh scripts/data-governance.ps1 status
pwsh scripts/data-governance.ps1 publish
pwsh scripts/data-governance.ps1 validate
```

`publish` regenera el glosario, el diccionario, el Mermaid, el historial si cambió la huella y `observatory/data/governance.json`.

## Qué no hace

No abre Oracle. No siembra filas. No declara el modelo desplegado como sincronizado. Para eso hace falta una sesión de solo lectura, autorizada, y guardar el resultado como `docs/data-governance/deployed-snapshot.json` con la misma forma canónica del modelo esperado.

## Descripciones

El tipo y las claves salen del DDL. El propósito de tabla sale de `docs/security-baseline/docs/07-DATA-MODEL.md` o de `docs/data-governance/annotations.json`. Una columna sin descripción queda en `exceptions.json` como deuda `APROBADA_COMO_DEUDA`. Esa excepción evita un falso bloqueo de la línea base y no convierte la descripción en revisada. Una columna nueva sin anotación ni excepción hace fallar `validate`.

## Observatorio

La sección Gobierno de Datos lee la instantánea embebida al construir el Observatorio. Si Oracle o el backend están apagados, la vista sigue mostrando la última instantánea y lo dice en el encabezado.
