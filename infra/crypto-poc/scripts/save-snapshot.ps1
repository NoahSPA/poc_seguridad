#Requires -Version 7.4
[CmdletBinding()]
param(
    [ValidateSet('Local', 'Docker')][string]$Mode = 'Local',
    [ValidatePattern('^[A-Za-z0-9][A-Za-z0-9_.-]{0,127}$')][string]$DockerNetwork = 'unijud-crypto-poc_crypto',
    [Parameter(Mandatory)][string]$PrimaryDirectory,
    [string]$SecondaryDirectory,
    [Parameter(Mandatory)][string]$TokenFile,
    [Parameter(Mandatory)][string]$CaFile,
    [Parameter(Mandatory)][uri]$Origin,
    [Parameter(Mandatory)][ValidatePattern('^GEN-[0-9]+$')][string]$SealGeneration,
    [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9_-]{1,100}$')][string]$ClusterId,
    [Parameter(Mandatory)][ValidateRange(1, 2147483647)][int[]]$KekVersions,
    [ValidatePattern('^[A-Za-z0-9_.:-]{1,128}$')][string]$OracleBackupId,
    [ValidatePattern('^[1-9][0-9]{0,19}$')][string]$OracleScn,
    [ValidatePattern('^[A-Za-z0-9_.:-]{1,128}$')][string]$OracleEvidenceId
)

$ErrorActionPreference = 'Stop'
$release = '2.7.3'
$image = 'quay.io/openbao/openbao:2.7.3@sha256:ba4b133eb9586630024e71a617e66f37f29cc3534cdd46a6233e098ceded8dc9'
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../..'))
$privateSids = if ($IsWindows) {
    @([Security.Principal.WindowsIdentity]::GetCurrent().User.Value, 'S-1-5-18', 'S-1-5-32-544')
}

function Get-OrdinaryItem([string]$Path, [bool]$Directory) {
    $item = Get-Item -LiteralPath $Path -Force
    if ($item.PSProvider.Name -ne 'FileSystem' -or $item.PSIsContainer -ne $Directory) {
        throw 'La ruta debe corresponder a un archivo o directorio del sistema de archivos.'
    }
    for ($cursor = $item; $null -ne $cursor; $cursor = if ($cursor -is [IO.DirectoryInfo]) { $cursor.Parent } else { $cursor.Directory }) {
        if ($cursor.Attributes.HasFlag([IO.FileAttributes]::ReparsePoint)) {
            throw 'La ruta debe quedar fuera de enlaces y puntos de reanálisis.'
        }
    }
    $item
}

function Assert-Private($Item) {
    $relative = [IO.Path]::GetRelativePath($repo, $Item.FullName)
    if (![IO.Path]::IsPathRooted($relative) -and $relative -ne '..' -and
        !$relative.StartsWith('..' + [IO.Path]::DirectorySeparatorChar)) {
        throw 'La credencial y los destinos de custodia deben quedar fuera del repositorio.'
    }
    if ($IsWindows) {
        $acl = Get-Acl -LiteralPath $Item.FullName
        if ($acl.GetOwner([Security.Principal.SecurityIdentifier]).Value -notin $privateSids) {
            throw 'El propietario de la ruta de custodia o credencial debe estar autorizado.'
        }
        foreach ($rule in $acl.GetAccessRules($true, $true, [Security.Principal.SecurityIdentifier])) {
            if ($rule.AccessControlType -eq 'Allow' -and $rule.IdentityReference.Value -notin $privateSids) {
                throw 'La ACL de custodia o de la credencial concede acceso a una identidad adicional.'
            }
        }
    } else {
        if (([int][IO.File]::GetUnixFileMode($Item.FullName) -band 63) -ne 0) {
            throw 'La ruta de custodia o credencial requiere permisos exclusivos del propietario.'
        }
    }
}

function Invoke-Tool([string]$Exe, [string[]]$Arguments, [hashtable]$Environment, [string]$StandardInput) {
    $info = [Diagnostics.ProcessStartInfo]::new($Exe)
    $info.UseShellExecute = $false
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $info.RedirectStandardInput = $true
    foreach ($argument in $Arguments) { $info.ArgumentList.Add($argument) }
    foreach ($name in @($info.Environment.Keys)) {
        if ($name -match '^(BAO|VAULT)_') { $null = $info.Environment.Remove($name) }
    }
    foreach ($entry in $Environment.GetEnumerator()) { $info.Environment[$entry.Key] = $entry.Value }
    $process = [Diagnostics.Process]::new()
    $process.StartInfo = $info
    try {
        if (!$process.Start()) { throw 'No se pudo iniciar la herramienta de respaldo.' }
        $out = $process.StandardOutput.ReadToEndAsync()
        $err = $process.StandardError.BaseStream.CopyToAsync([IO.Stream]::Null)
        if ($StandardInput) { $process.StandardInput.Write($StandardInput + "`n") }
        $process.StandardInput.Close()
        $process.WaitForExit()
        $null = $err.GetAwaiter().GetResult()
        @{ ExitCode = $process.ExitCode; Output = $out.GetAwaiter().GetResult() }
    } finally {
        $process.Dispose()
    }
}

function Assert-ClusterStatus($Result) {
    if ($Result.ExitCode -ne 0) { throw 'OpenBao no está disponible mediante TLS verificado.' }
    try { $status = ConvertFrom-Json -InputObject $Result.Output -AsHashtable }
    catch { throw 'Respuesta de estado incompatible.' }
    if ($status.version -cne $release -or $status.cluster_id -cne $ClusterId -or
        $status.storage_type -cne 'raft' -or $status.initialized -ne $true -or $status.sealed -ne $false) {
        throw 'El estado de OpenBao no coincide con el clúster Raft previsto.'
    }
}

if (!$Origin.IsAbsoluteUri -or $Origin.Scheme -ne 'https' -or $Origin.UserInfo -or
    $Origin.AbsolutePath -ne '/' -or $Origin.Query -or $Origin.Fragment) {
    throw 'Se requiere un origen HTTPS sin credenciales, ruta, consulta ni fragmento.'
}
$oracleFields = @($OracleBackupId, $OracleScn, $OracleEvidenceId) | Where-Object { $_ }
if (@($oracleFields).Count -notin @(0, 3)) { throw 'El respaldo Oracle requiere ID, SCN y referencia a su evidencia.' }

$tokenItem = Get-OrdinaryItem $TokenFile $false
Assert-Private $tokenItem
if ($tokenItem.Length -lt 1 -or $tokenItem.Length -gt 4096) { throw 'Archivo de credencial fuera del límite permitido.' }
$ca = Get-OrdinaryItem $CaFile $false
$roots = @(Get-OrdinaryItem $PrimaryDirectory $true)
if ($SecondaryDirectory) { $roots += Get-OrdinaryItem $SecondaryDirectory $true }
foreach ($root in $roots) { Assert-Private $root }
if ($roots.Count -eq 2 -and $roots[0].FullName -eq $roots[1].FullName) {
    throw 'Los destinos deben ser directorios distintos.'
}

$id = [guid]::NewGuid().ToString('N')
$paths = @($roots | ForEach-Object { Join-Path $_.FullName "$id.snap" })
$partial = "$($paths[0]).partial"
$originText = $Origin.GetLeftPart([UriPartial]::Authority)
$token = $null
try {
    if ($Mode -eq 'Local') {
        $exe = (Get-Command bao -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
        $version = Invoke-Tool $exe @('version') @{} ''
        if ($version.ExitCode -ne 0 -or $version.Output -notmatch '^OpenBao v2\.7\.3(?:[\s,(]|$)') {
            throw 'Se requiere el CLI OpenBao 2.7.3.'
        }
        $cliEnv = @{ BAO_ADDR = $originText; BAO_CACERT = $ca.FullName; BAO_CLIENT_TIMEOUT = '300s'; BAO_MAX_RETRIES = '0' }
        Assert-ClusterStatus (Invoke-Tool $exe @('status', '-format=json') $cliEnv '')
    } else {
        if ($originText -cne 'https://openbao:8200') {
            throw 'El modo Docker usa el nombre TLS de OpenBao en la red criptográfica interna.'
        }
        if ($ca.FullName.Contains(',') -or $roots[0].FullName.Contains(',')) { throw 'Docker requiere rutas de montaje sin comas.' }
        $exe = (Get-Command docker -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
        $docker = @('run', '--rm', '--pull=never', '--network', $DockerNetwork, '--read-only',
            '--user', '100:1000', '--cap-drop=ALL', '--security-opt=no-new-privileges:true',
            '--env', "BAO_ADDR=$originText", '--env', 'BAO_CACERT=/tls/ca.pem',
            '--env', 'BAO_CLIENT_TIMEOUT=300s', '--env', 'BAO_MAX_RETRIES=0',
            '--mount', "type=bind,source=$($ca.FullName),target=/tls/ca.pem,readonly")
        Assert-ClusterStatus (Invoke-Tool $exe ($docker + @('--entrypoint', '/usr/bin/bao', $image, 'status', '-format=json')) @{} '')
    }

    $token = [IO.File]::ReadAllText($tokenItem.FullName).Trim()
    if ($token -cnotmatch '^[A-Za-z0-9._-]{10,1024}$') { throw 'Formato de credencial inválido.' }
    if ($Mode -eq 'Local') {
        $cliEnv.BAO_TOKEN = $token
        try {
            $save = Invoke-Tool $exe @('operator', 'raft', 'snapshot', 'save', $partial) $cliEnv ''
        } finally {
            $revoke = Invoke-Tool $exe @('token', 'revoke', '-self') $cliEnv ''
            $cliEnv.Clear()
        }
        if ($save.ExitCode -ne 0 -or $revoke.ExitCode -ne 0) {
            throw 'Falló el snapshot o la revocación. Verifique la credencial efímera mediante el operador emisor.'
        }
    } else {
        $dockerScript = @'
umask 077
IFS= read -r BAO_TOKEN || exit 70
export BAO_TOKEN
bao operator raft snapshot save /output/SNAPSHOT_ID.snap.partial >/dev/null 2>&1
saved=$?
bao token revoke -self >/dev/null 2>&1
revoked=$?
[ "$saved" = 0 ] && [ "$revoked" = 0 ]
'@.Replace('SNAPSHOT_ID', $id).Replace("`r`n", "`n")
        $save = Invoke-Tool $exe ($docker + @('-i', '--mount', "type=bind,source=$($roots[0].FullName),target=/output",
            '--entrypoint', '/bin/sh', $image, '-c', $dockerScript)) @{} $token
        if ($save.ExitCode -ne 0) { throw 'Falló el snapshot o la revocación. Verifique la credencial efímera mediante el operador emisor.' }
    }
} finally {
    $token = $null
}

$file = Get-OrdinaryItem $partial $false
if ($file.Length -le 0) { throw 'El snapshot devuelto está vacío.' }
if (!$IsWindows) { [IO.File]::SetUnixFileMode($partial, [IO.UnixFileMode]'UserRead, UserWrite') }
Assert-Private $file
$sha = (Get-FileHash -Algorithm SHA256 -LiteralPath $partial).Hash.ToLowerInvariant()
[IO.File]::Move($partial, $paths[0])
if ($paths.Count -eq 2) {
    $secondaryPartial = "$($paths[1]).partial"
    [IO.File]::Copy($paths[0], $secondaryPartial, $false)
    Assert-Private (Get-OrdinaryItem $secondaryPartial $false)
    [IO.File]::Move($secondaryPartial, $paths[1])
}
foreach ($path in $paths) {
    if ((Get-FileHash -Algorithm SHA256 -LiteralPath $path).Hash.ToLowerInvariant() -cne $sha) {
        throw 'El hash de una copia final no coincide.'
    }
}
$metadata = [ordered]@{
    schemaVersion = 1
    snapshotId = $id
    snapshotSha256 = $sha
    clusterId = $ClusterId
    openBaoVersion = $release
    image = if ($Mode -eq 'Docker') { $image } else { $null }
    sealGeneration = $SealGeneration
    kekAlias = 'unijud-reservados'
    kekVersions = @($KekVersions | Sort-Object -Unique)
    kekInventorySource = 'OPERATOR'
    oracleBackupId = $OracleBackupId
    oracleScn = $OracleScn
    oracleEvidenceId = $OracleEvidenceId
    utc = [DateTime]::UtcNow.ToString('o')
    copies = $paths.Count
    copyIntegrity = 'SHA256_VERIFIED'
    independence = 'PENDING'
    state = if ($paths.Count -eq 2 -and $OracleBackupId) { 'COORDINATED_CANDIDATE' } else { 'PRELIMINARY' }
    restoreResult = 'PENDING'
    activation = 'PENDING'
}
$json = $metadata | ConvertTo-Json
foreach ($directory in $roots) {
    $inventory = Join-Path $directory.FullName "$id.inventory.json"
    [IO.File]::WriteAllText("$inventory.partial", $json)
    if (!$IsWindows) { [IO.File]::SetUnixFileMode("$inventory.partial", [IO.UnixFileMode]'UserRead, UserWrite') }
    Assert-Private (Get-OrdinaryItem "$inventory.partial" $false)
    [IO.File]::Move("$inventory.partial", $inventory)
}
$json
