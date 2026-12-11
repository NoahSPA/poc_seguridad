# Operar la auditoría de la PoC

Desde PowerShell, crea una bitácora aislada e inyecta tres credenciales distintas sin imprimir sus valores. Conserva sus valores en la custodia aprobada si quieres reutilizar ese archivo después de cerrar la consola.

```powershell
$env:POC_AUDIT_DB_PATH = Join-Path (Get-Location) ".poc/audit/$([guid]::NewGuid().ToString('N'))/eventos"
foreach ($auditVarName in 'OWNER', 'WRITER', 'READER') {
    $auditPassword = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
    [Environment]::SetEnvironmentVariable("POC_AUDIT_DB_${auditVarName}_PASSWORD", $auditPassword, 'Process')
}
Remove-Variable auditPassword
.\scripts\start.ps1 -ReservedFixtures -EncryptedFixtures -AuditFixtures
```

El script pide claves de login sintéticas distintas para `consulta-demo`, `lector-civil`, `lector-laboral` y `auditor-demo`. Antes del arranque HTTPS, aprovisiona el archivo y le quita al proceso HTTP la credencial propietaria. Los componentes de compilación no heredan las credenciales de BD de auditoría. Para reabrir una bitácora después de detener el servidor, usa la misma ruta y las mismas credenciales. Reserva los procedimientos de respaldo y limpieza al propietario de la BD, fuera de la ejecución HTTP.

1. Inicia sesión como `lector-civil` con una clave pública de prueba provisionada. En el origen HTTPS local solicita el desafío para `C-310-2026` y firma el mensaje antes de pedir `/api/v1/causas/reservadas/contenido?rit=C-310-2026` en esa misma sesión. El adjunto sintético solo se entrega cuando se confirma su fila de auditoría. [Protocolo](../api/INVENTARIO.md#prueba-de-posesión-en-entregas)
2. Cierra sesión e inicia como `auditor-demo`. Abre `/api/v1/auditoria/eventos?usuario=lector-civil&accion=RESERVED_CONTENT_ACCESS&resultado=RELEASE_AUTHORIZED`. La respuesta es JSON paginado. También se puede filtrar por dispositivo, IP o intervalo de fechas UTC con `desde` inclusivo y `hasta` exclusivo.
3. Para revisar el registro de esa búsqueda, pesquisa `accion=AUDIT_QUERY_EXECUTED`. La respuesta muestra las búsquedas anteriores. La búsqueda actual se registra después de leer su página y antes de que se responda. Para recorrer varias páginas sobre el mismo intervalo, conserva un valor fijo de `hasta`.

El ciclo de pruebas `.\scripts\start.ps1 -BuildOnly` aprovisiona una bitácora descartable, verifica filtros y privilegios y retira temporalmente el permiso de escritura para comprobar el fallo cerrado. [Inventario de API](../api/INVENTARIO.md)

La cuenta escritora reutiliza hasta diez conexiones locales y el pool se cierra al detener la aplicación. La cuenta de pesquisa conserva su conexión de solo lectura. Los grants se consultan a cada solicitud y la entrega exige confirmar la escritura síncrona. Una conexión escritora indisponible hace fallar la operación protegida. [Medición y verificación](../../evidence/g7/PERFORMANCE-REPORT.md)
