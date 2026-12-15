#Requires -Version 7.4
[CmdletBinding()]
param(
    [string]$CredentialDirectory = (Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'UNIJUD-Cryptolab-2645338438'),
    [string]$Jar = (Join-Path $PSScriptRoot '../backend/target/unijud-poc-0.1.0-SNAPSHOT.jar'),
    [string]$JavaHome = (Join-Path $PSScriptRoot '../.tools/jdk-25.0.5.1+2')
)
if (!$IsWindows) { throw 'El arnés usa la custodia de laboratorio de Windows.' }
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$oracleName = 'unijud-crypto-oracle-20261213'
$target = @(docker inspect --type container $oracleName | ConvertFrom-Json)
if ($target.Count -ne 1 -or $target[0].Name -cne "/$oracleName" -or $target[0].State.Status -ne 'running' -or
    $target[0].HostConfig.NetworkMode -ne 'none' -or @($target[0].HostConfig.PortBindings.PSObject.Properties).Count -ne 0) {
    throw 'No se encontró el contenedor aislado autorizado.'
}
$id = $target[0].Id
function Assert-ClosedLab {
    $sql = @'
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
SET HEADING OFF FEEDBACK OFF PAGESIZE 0 ECHO OFF
SELECT dbid||';'||name FROM v$database;
ALTER SESSION SET CONTAINER=CRYPTOPDB;
SELECT SYS_CONTEXT('USERENV','CON_NAME') FROM dual;
SELECT estado||';'||secuencia FROM crypto_owner.crypto_activacion WHERE id=1;
SELECT COUNT(*) FROM crypto_owner.crypto_documento;
EXIT SUCCESS
'@
    $out = @($sql | docker exec -i -u oracle -e ORACLE_SID=CRYPT19 $id sqlplus -L -S '/ as sysdba' |
        ForEach-Object { $_.Trim() } | Where-Object { $_ })
    if (($out -join ',') -cne '2645338438;CRYPT19,CRYPTOPDB,CLOSED;0,0') {
        throw 'Laboratorio, fence o tabla protegida inesperados.'
    }
    'DBID=2645338438;PDB=CRYPTOPDB;FENCE=CLOSED;SEQUENCE=0;PROTECTED_DOCUMENTS=0'
}
Assert-ClosedLab
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$databaseMounts = @(foreach ($account in 'UNIJUD_APP','AUDIT_WRITER','AUDIT_READER') {
    $source = Get-Item -LiteralPath (Join-Path $CredentialDirectory $account)
    if ($source.PSIsContainer -or $source.LinkType -or $source.FullName.Contains(',')) {
        throw 'Archivo privado de identidad inválido.'
    }
    '--mount'
    "type=bind,source=$($source.FullName),target=/runtime-sql/$account,readonly"
})
$java = (Get-Item -LiteralPath (Join-Path $JavaHome 'bin/javac.exe')).FullName
$runnerImage = [string](docker image inspect unijud-poc:local --format '{{.Id}}')
$image = 'quay.io/openbao/openbao@sha256:ba4b133eb9586630024e71a617e66f37f29cc3534cdd46a6233e098ceded8dc9'
$name = 'unijud-agent-oracle-test-' + [guid]::NewGuid().ToString('N')
$sinkVolume = "$name-sink"
$base = Join-Path ([IO.Path]::GetTempPath()) $name
$null = [IO.Directory]::CreateDirectory($base)
$started = $false
$volumeCreated = $false
$key = [Security.Cryptography.RSA]::Create(2048)
try {
    $owner = [Security.Principal.WindowsIdentity]::GetCurrent().User
    $acl = Get-Acl -LiteralPath $base
    $acl.SetAccessRuleProtection($true,$false)
    $acl.SetAccessRule([Security.AccessControl.FileSystemAccessRule]::new(
        $owner,'FullControl','ContainerInherit,ObjectInherit','None','Allow'))
    Set-Acl -LiteralPath $base -AclObject $acl
    $engine = Join-Path $base 'app'
    $webtls = Join-Path $base 'webtls'
    $control = Join-Path $base 'control'
    foreach ($directory in @($engine,$webtls,$control)) { $null = [IO.Directory]::CreateDirectory($directory) }
    $request = [Security.Cryptography.X509Certificates.CertificateRequest]::new('CN=localhost',$key,
        [Security.Cryptography.HashAlgorithmName]::SHA256,[Security.Cryptography.RSASignaturePadding]::Pkcs1)
    $san = [Security.Cryptography.X509Certificates.SubjectAlternativeNameBuilder]::new()
    $san.AddDnsName('localhost')
    $request.CertificateExtensions.Add($san.Build())
    $certificate = $request.CreateSelfSigned([DateTimeOffset]::UtcNow.AddMinutes(-1),[DateTimeOffset]::UtcNow.AddMinutes(20))
    $password = [guid]::NewGuid().ToString('N')
    try {
        [IO.File]::WriteAllBytes((Join-Path $webtls 'app.p12'),$certificate.Export(
            [Security.Cryptography.X509Certificates.X509ContentType]::Pfx,$password))
        [IO.File]::WriteAllText((Join-Path $webtls 'password'),$password)
    } finally { $certificate.Dispose(); $password = $null }
    $archive = [IO.Compression.ZipFile]::OpenRead((Get-Item -LiteralPath $Jar).FullName)
    try {
        foreach ($entry in $archive.Entries) {
            if (!$entry.Name -or $entry.FullName -cnotmatch '^BOOT-INF/(classes|lib)/' -or $entry.FullName.Contains('..')) { continue }
            $destination = Join-Path $engine $entry.FullName
            $null = [IO.Directory]::CreateDirectory((Split-Path $destination))
            [IO.Compression.ZipFileExtensions]::ExtractToFile($entry,$destination)
        }
    } finally { $archive.Dispose() }
    $classpath = (Join-Path $engine 'BOOT-INF/classes') + ';' + (Join-Path $engine 'BOOT-INF/lib/*')
    $probe = Join-Path $PSScriptRoot 'crypto-lab/AgentOracleProbe.java'
    $access = Join-Path $PSScriptRoot 'crypto-lab/TransitProbeAccess.java'
    & $java -cp $classpath -d (Join-Path $engine 'BOOT-INF/classes') $probe $access

    $support = Join-Path $repo 'infra/crypto-poc'
    $bootstrap = [IO.File]::ReadAllText((Join-Path $PSScriptRoot 'crypto-lab/start-transit-agent.sh')).Replace("`r`n","`n")
    $entry = Join-Path $base 'bootstrap.sh'
    [IO.File]::WriteAllText($entry,$bootstrap)
    $isolation = @('--pull=never','--network',"container:$id",'--read-only','--log-driver','none',
        '--cap-drop=ALL','--security-opt','no-new-privileges','--tmpfs','/tmp:rw,noexec,nosuid,nodev')
    docker volume create --driver local --opt type=tmpfs --opt device=tmpfs `
        --opt 'o=size=8m,mode=0770,uid=10002,gid=10001,noexec,nosuid,nodev' $sinkVolume | Out-Null
    $volumeCreated = $true
    docker run -d --name $name @isolation --user 10002:10001 --mount "type=volume,source=$sinkVolume,target=/sink,volume-nocopy" `
        --mount "type=bind,source=$control,target=/control" --mount "type=bind,source=$entry,target=/bootstrap.sh,readonly" `
        --mount "type=bind,source=$support/policies,target=/policies,readonly" `
        --mount "type=bind,source=$support/config,target=/config,readonly" --entrypoint /bin/sh $image /bootstrap.sh | Out-Null
    $started = $true
    $attempt = 0
    while (!(Test-Path -LiteralPath (Join-Path $control 'bao-ready')) -and ++$attempt -lt 25) { Start-Sleep -Seconds 1 }
    if (!(Test-Path -LiteralPath (Join-Path $control 'bao-ready'))) { throw 'OpenBao desechable no inició.' }

    docker run --rm @isolation @databaseMounts --mount "type=bind,source=$engine,target=/app/classes,readonly" `
        --mount "type=volume,source=$sinkVolume,target=/agent-sink,readonly,volume-nocopy" --mount "type=bind,source=$webtls,target=/webtls,readonly" `
        --mount "type=bind,source=$control,target=/control" --entrypoint java $runnerImage `
        -cp '/app/classes/BOOT-INF/classes:/app/classes/BOOT-INF/lib/*' cl.unijud.poc.shareds.audit.AgentOracleProbe
} finally {
    $key.Dispose()
    foreach ($status in 'replacement-requested','replacement-issued','agent-categories') {
        $marker = if ($control) { Join-Path $control $status }
        if ($marker -and (Test-Path -LiteralPath $marker)) {
            Get-Content -LiteralPath $marker | Where-Object { $_ -match '^[A-Z-]+$|^[a-z0-9 ]+=[0-9]+$' }
        }
    }
    if ($started) { docker rm -f $name | Out-Null }
    if ($volumeCreated) { docker volume rm $sinkVolume | Out-Null }
    $item = Get-Item -LiteralPath $base
    if ($item.FullName -ceq $base -and $item.Name -match '^unijud-agent-oracle-test-[0-9a-f]{32}$' -and
        $item.Parent.FullName -eq [IO.Path]::GetTempPath().TrimEnd([IO.Path]::DirectorySeparatorChar)) {
        Remove-Item -LiteralPath $base -Recurse -Force
    }
    Assert-ClosedLab
}
