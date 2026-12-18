# Matriz de autorización — `consulta-demo`

## Identidad evaluada

| Campo | Valor |
|---|---|
| Usuario | `consulta-demo` |
| Rol | `CONSULTOR` |
| Tribunal | `CIVIL-01` |
| Fuente del perfil | `GET /api/v1/perfil` |
| Motor | Oracle 19c aislado, PDB `UNIJUDPDB` |
| Runtime | `unijud-app` saludable; imagen Docker Oracle-only |
| Fecha UTC | `2026-12-17T23:17:00Z` |
| Certificado | `10F48430BB125BF81E90554E9AE992DFAC4A0B210A03604BF77EBAE677AE68FC` |

## Permisos declarados por el perfil

La sesión informó estos permisos vigentes, todos con alcance `Tribunal CIVIL-01`:

`CAUSA_BUSCAR`, `CAUSA_LISTAR`, `CAUSA_VISUALIZAR`, `DOCUMENTO_LISTAR`, `DOCUMENTO_VISUALIZAR`, `PERSONA_BUSCAR_NOMBRE_PROCESAL`, `PERSONA_BUSCAR_RUT`, `PERSONA_VISUALIZAR`.

La presencia de un permiso en el perfil no sustituye la evaluación por recurso. Cada request vuelve a evaluarse en backend.

## Casos verificados

| Grupo | Casos | Resultado esperado | Resultado |
|---|---|---:|---|
| Consulta pública | Consulta de causa pública, RIT inexistente y conflicto de alta | `200`, `404`, `409` según caso | OK |
| Modelo judicial | Consulta/listado/alta/modificación de causas | Denegación para operaciones no asignadas | OK |
| Reserva | Aplicar reserva, levantar reserva y consulta reservada directa | `403` | OK |
| Contenido protegido | Verificación, desafío de posesión y descarga | `403` sin contenido | OK |
| Grants | Alta ordinaria, alta excepcional y revocación desde cuenta sin autoridad | `403` sin contenido | OK |
| Simulación | Consulta y contenido excepcional | `403` sin contenido | OK |
| Auditoría | Pesquisa de eventos | `403` sin contenido | OK |
| Administración | Roles, permisos, cuentas, baja y cierre | `403` sin contenido | OK |
| Sesión | Rutas mutables sin autorización o CSRF | `401`/`403`, cuerpo vacío | OK |
| Grant de terceros | Acceso posterior a expiración y revocación | `403` | OK |
| Ruta no catalogada | Endpoint no declarado | `403` | OK |

## Resultado de ejecución

- Matriz completa: **84 casos**.
- Fallos: **0**.
- Respuestas denegadas con contenido: **0**.
- Resultado: **VERIFICADO para la matriz ejecutada**.
- Evidencia primaria: [`resultado.json`](negative-matrix/resultado.json).
- CSV reproducible: [`matriz.csv`](negative-matrix/matriz.csv).
- Comando: `pwsh -NoProfile -File scripts/negative-matrix.ps1`.

## Límites

Esta ficha documenta la matriz API/E2E ejecutada con la identidad `consulta-demo`. No equivale por sí sola a una autorización institucional ni cubre la decisión de negocio de todos los roles. La consulta positiva de la pantalla Angular debe repetirse después del ajuste del frontend que alineó `C-100-2026` con `/api/v1/causas/publicas`.

## Repetición

1. Levantar Oracle y `unijud-app` con Compose.
2. Confirmar el perfil de `consulta-demo` en la pantalla de inicio.
3. Ejecutar la matriz con el comando indicado.
4. Comparar `resultado.json`, `matriz.csv`, certificado y fecha UTC.
5. Si cambia un estado, no actualizar el esperado para ocultar el fallo: investigar la causa y registrar una nueva evidencia.
