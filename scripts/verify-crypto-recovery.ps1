#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)] [string] $ExpectedCsv,
    [Parameter(Mandatory)] [string] $RecoveredCsv
)
$ErrorActionPreference = 'Stop'

# Entradas de laboratorio generadas antes del respaldo y tras la lectura autorizada.
# El resumen contiene conteos. Los archivos de entrada permanecen con el operador.
function Read-Corpus([string] $Path) {
    $rows = @{}
    foreach ($row in Import-Csv -LiteralPath $Path) {
        if ($row.documentId -notmatch '^[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}$' -or
            $row.contentVersion -notmatch '^[1-9][0-9]*$' -or $row.kekVersion -notmatch '^[1-9][0-9]*$' -or
            $row.sha256 -notmatch '^[a-fA-F0-9]{64}$') { throw 'Entrada de corpus inválida.' }
        $key = "$($row.documentId.ToLowerInvariant())/$($row.contentVersion)"
        if ($rows.ContainsKey($key)) { throw 'Hay documentos y versiones duplicados.' }
        $rows[$key] = $row
    }
    if ($rows.Count -eq 0) { throw 'Falta el corpus de prueba.' }
    $rows
}

$expected = Read-Corpus $ExpectedCsv
$recovered = Read-Corpus $RecoveredCsv
$matched = 0
foreach ($key in $expected.Keys) {
    if ($recovered.ContainsKey($key) -and $expected[$key].sha256 -eq $recovered[$key].sha256 -and
        $expected[$key].kekVersion -ceq $recovered[$key].kekVersion) { $matched++ }
}
[ordered]@{
    utc = [DateTime]::UtcNow.ToString('o')
    expected = $expected.Count
    recovered = $recovered.Count
    matched = $matched
    versions = @($expected.Values.kekVersion | Sort-Object -Unique)
} | ConvertTo-Json
if ($matched -ne $expected.Count -or $matched -ne $recovered.Count) {
    throw 'El contenido o el inventario de versiones recuperado difiere del corpus del punto de respaldo.'
}
