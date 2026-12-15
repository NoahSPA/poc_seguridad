#Requires -Version 7.4
[CmdletBinding()]
param()
if (!$IsWindows) { throw 'La prueba de doble CLI requiere Windows.' }
$ErrorActionPreference = 'Stop'
$testRoot = Join-Path ([IO.Path]::GetTempPath()) ('unijud-snapshot-test-' + [guid]::NewGuid().ToString('N'))
$null = [IO.Directory]::CreateDirectory($testRoot)
try {
    $sid = [Security.Principal.WindowsIdentity]::GetCurrent().User
    $acl = Get-Acl -LiteralPath $testRoot
    $acl.SetAccessRuleProtection($true, $false)
    $acl.SetAccessRule([Security.AccessControl.FileSystemAccessRule]::new($sid, 'FullControl', 'ContainerInherit,ObjectInherit', 'None', 'Allow'))
    Set-Acl -LiteralPath $testRoot -AclObject $acl
    $fixture = @'
    function Invoke-Tool([string]$Exe, [string[]]$Arguments, [hashtable]$Environment, [string]$StandardInput) {
        $cluster = $env:UNIJUD_SNAPSHOT_TEST_CLUSTER ?? 'fixture-raft'
        $syntheticToken = 'fixture-token-123'
        if ($Arguments[0] -eq 'version') {
            return @{ ExitCode = 0; Output = 'OpenBao v2.7.3 (fixture)' }
        }
        if ('status' -in $Arguments) {
            if ($Environment.BAO_TOKEN) { throw 'El token se entregó antes de verificar el clúster.' }
            $status = @{ storage_type='raft'; version='2.7.3'; cluster_id=$cluster; initialized=$true; sealed=$false }
            return @{ ExitCode = 0; Output = ($status | ConvertTo-Json -Compress) }
        }
        if ($Exe -eq 'docker') {
            if (($Arguments -join ' ').Contains($syntheticToken) -or $StandardInput -cne $syntheticToken) {
                throw 'El token para Docker debe entrar exclusivamente por stdin.'
            }
            if ('--pull=never' -notin $Arguments -or '--read-only' -notin $Arguments -or 'unijud-crypto-poc_crypto' -notin $Arguments) {
                throw 'Se relajó el aislamiento de la herramienta Docker.'
            }
            $bind = $Arguments | Where-Object { $_.EndsWith(',target=/output') }
            $hostDirectory = $bind.Split(',')[1].Substring(7)
            if ($Arguments[-1] -notmatch '/output/(?<file>[0-9a-f]{32}\.snap\.partial)') {
                throw 'No se encontró la ruta parcial del snapshot.'
            }
            [IO.File]::WriteAllText((Join-Path $hostDirectory $Matches.file), 'synthetic raft bytes')
            return @{ ExitCode = 0; Output = '' }
        }
        if ($Environment.BAO_TOKEN -cne $syntheticToken -or $syntheticToken -in $Arguments) {
            throw 'El token local debe entregarse en el entorno del proceso hijo.'
        }
        if ($Arguments[0] -eq 'operator') {
            [IO.File]::WriteAllText($Arguments[-1], 'synthetic raft bytes')
            return @{ ExitCode = 0; Output = '' }
        }
        if ($Arguments[0] -eq 'token' -and $Arguments[-1] -eq '-self') {
            return @{ ExitCode = if ($env:UNIJUD_SNAPSHOT_TEST_REVOKE -eq 'fail') { 25 } else { 0 }; Output = '' }
        }
        throw 'Invocación de CLI inesperada.'
    }
    function Get-Command([string]$Name, [string]$CommandType) { @{ Source = $Name } }
'@
    $primary = Join-Path $testRoot 'primary'
    $secondary = Join-Path $testRoot 'secondary'
    $null = [IO.Directory]::CreateDirectory($primary)
    $null = [IO.Directory]::CreateDirectory($secondary)
    $token = Join-Path $testRoot 'fixture-token'
    $ca = Join-Path $testRoot 'fixture-ca'
    [IO.File]::WriteAllText($token, 'fixture-token-123')
    [IO.File]::WriteAllText($ca, 'fixture')
    $params = @{
        PrimaryDirectory = $primary
        TokenFile = $token
        CaFile = $ca
        Origin = 'https://openbao:8200'
        SealGeneration = 'GEN-999'
        ClusterId = 'fixture-raft'
        KekVersions = @(1, 3)
    }
    $scriptFile = Join-Path (Split-Path $PSScriptRoot) 'scripts/save-snapshot.ps1'
    $repoRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../..'))
    $ast = [System.Management.Automation.Language.Parser]::ParseFile($scriptFile, [ref]$null, [ref]$null)
    $invoke = $ast.Find({ param($node)
        $node -is [System.Management.Automation.Language.FunctionDefinitionAst] -and $node.Name -eq 'Invoke-Tool'
    }, $true)
    $subject = [IO.File]::ReadAllText($scriptFile)
    $subject = $subject.Remove($invoke.Extent.StartOffset, $invoke.Extent.EndOffset - $invoke.Extent.StartOffset).
        Insert($invoke.Extent.StartOffset, $fixture)
    $subject = $subject.Replace('(Join-Path $PSScriptRoot ''../../..'')', "('$repoRoot')")
    $script = [scriptblock]::Create($subject)
    $local = & $script @params | ConvertFrom-Json
    if ($local.state -ne 'PRELIMINARY' -or $local.copies -ne 1 -or $local.activation -ne 'PENDING') {
        throw 'Inventario preliminar inválido.'
    }
    $docker = & $script @params -Mode Docker -SecondaryDirectory $secondary -OracleBackupId 'LAB-RMAN' -OracleScn '123' -OracleEvidenceId 'LAB-EVIDENCE' | ConvertFrom-Json
    if ($docker.state -ne 'COORDINATED_CANDIDATE' -or $docker.independence -ne 'PENDING' -or $docker.copies -ne 2 -or
        $docker.snapshotSha256 -ne (Get-FileHash -LiteralPath (Join-Path $secondary "$($docker.snapshotId).snap")).Hash) {
        throw 'Inventario coordinado inválido.'
    }
    $env:UNIJUD_SNAPSHOT_TEST_CLUSTER = 'otro-cluster'
    try { & $script @params; throw 'Se aceptó un clúster incorrecto.' }
    catch { if ($_.Exception.Message -notmatch 'estado de OpenBao no coincide') { throw } }
    $env:UNIJUD_SNAPSHOT_TEST_CLUSTER = $null
    $env:UNIJUD_SNAPSHOT_TEST_REVOKE = 'fail'
    try { & $script @params; throw 'Se aceptó una revocación fallida.' }
    catch { if ($_.Exception.Message -notmatch 'Falló el snapshot o la revocación') { throw } }
    if (@(Get-ChildItem -LiteralPath $primary -Filter '*.inventory.json').Count -ne 2) {
        throw 'El fallo creó un inventario final.'
    }
    'SNAPSHOT-LOCAL-PRELIMINARY-PASS'
    'SNAPSHOT-DOCKER-CANDIDATE-PASS'
    'SNAPSHOT-WRONG-CLUSTER-PASS'
    'SNAPSHOT-REVOCATION-FAIL-CLOSED-PASS'
} finally {
    $env:UNIJUD_SNAPSHOT_TEST_CLUSTER = $null
    $env:UNIJUD_SNAPSHOT_TEST_REVOKE = $null
    $resolved = (Get-Item -LiteralPath $testRoot).FullName
    if ($resolved -eq $testRoot -and [IO.Path]::GetFileName($resolved) -match '^unijud-snapshot-test-[0-9a-f]{32}$' -and
        (Split-Path $resolved) -eq [IO.Path]::GetTempPath().TrimEnd([IO.Path]::DirectorySeparatorChar)) {
        Remove-Item -LiteralPath $resolved -Recurse -Force
    }
}

