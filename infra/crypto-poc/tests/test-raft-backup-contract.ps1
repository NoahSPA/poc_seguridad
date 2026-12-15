#Requires -Version 7.4
[CmdletBinding()]
param()
if (!$IsWindows) { throw 'Este ensayo prepara custodia temporal mediante ACL de Windows.' }
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$root = Split-Path $PSScriptRoot
$policies = Join-Path $root 'policies'
$image = 'quay.io/openbao/openbao@sha256:ba4b133eb9586630024e71a617e66f37f29cc3534cdd46a6233e098ceded8dc9'
$name = 'unijud-raft-test-' + [guid]::NewGuid().ToString('N')
$base = Join-Path ([IO.Path]::GetTempPath()) $name
$network = "$name-net"
$networkCreated = $false
$containerCreated = $false
$testKey = [Security.Cryptography.RSA]::Create(2048)
$null = [IO.Directory]::CreateDirectory($base)
try {
    $sid = [Security.Principal.WindowsIdentity]::GetCurrent().User
    $acl = Get-Acl -LiteralPath $base
    $acl.SetAccessRuleProtection($true, $false)
    $acl.SetAccessRule([Security.AccessControl.FileSystemAccessRule]::new($sid, 'FullControl', 'ContainerInherit,ObjectInherit', 'None', 'Allow'))
    Set-Acl -LiteralPath $base -AclObject $acl
    $tls = Join-Path $base 'tls'
    $vault = Join-Path $base 'backup'
    $handoff = Join-Path $base 'handoff'
    $null = [IO.Directory]::CreateDirectory($tls)
    $null = [IO.Directory]::CreateDirectory($vault)
    $null = [IO.Directory]::CreateDirectory($handoff)
    $cert = [Security.Cryptography.X509Certificates.CertificateRequest]::new('CN=openbao', $testKey,
        [Security.Cryptography.HashAlgorithmName]::SHA256, [Security.Cryptography.RSASignaturePadding]::Pkcs1)
    $cert.CertificateExtensions.Add([Security.Cryptography.X509Certificates.X509BasicConstraintsExtension]::new($true, $false, 0, $true))
    $san = [Security.Cryptography.X509Certificates.SubjectAlternativeNameBuilder]::new()
    $san.AddDnsName('openbao')
    $cert.CertificateExtensions.Add($san.Build())
    $leaf = $cert.CreateSelfSigned([DateTimeOffset]::UtcNow.AddMinutes(-1), [DateTimeOffset]::UtcNow.AddMinutes(20))
    $caPath = Join-Path $tls 'ca.pem'
    [IO.File]::WriteAllText($caPath, $leaf.ExportCertificatePem())
    [IO.File]::WriteAllText((Join-Path $tls 'ca-key.pem'), $testKey.ExportPkcs8PrivateKeyPem())
    $leaf.Dispose()

    docker network create --internal $network | Out-Null
    $networkCreated = $true
    docker run --detach --name $name --pull=never --network $network --network-alias openbao --read-only --log-driver none `
        --cap-drop ALL --security-opt no-new-privileges --tmpfs /tmp:rw,noexec,nosuid,nodev `
        --mount "type=bind,source=$tls,target=/tls,readonly" --mount "type=bind,source=$policies,target=/policies,readonly" `
        --mount "type=bind,source=$handoff,target=/handoff" `
        --entrypoint /bin/sh $image -c 'exec sleep 300' | Out-Null
    $containerCreated = $true
    $bootstrap = [IO.File]::ReadAllText((Join-Path $PSScriptRoot 'raft-backup-contract.sh')).Replace("`r`n", "`n")
    $bootstrap | docker exec -i $name /bin/sh -s
    $tokenPath = Join-Path $handoff 'token'
    $clusterPath = Join-Path $handoff 'cluster-id'
    $cluster = [IO.File]::ReadAllText($clusterPath).Trim()
    $save = Join-Path $root 'scripts/save-snapshot.ps1'
    $report = & $save -Mode Docker -DockerNetwork $network -Origin https://openbao:8200 -CaFile $caPath `
        -TokenFile $tokenPath -ClusterId $cluster -SealGeneration GEN-000 -KekVersions 1 -PrimaryDirectory $vault | ConvertFrom-Json
    $snapshot = Join-Path $vault "$($report.snapshotId).snap"
    if ($report.state -ne 'PRELIMINARY' -or $report.copies -ne 1 -or $report.activation -ne 'PENDING' -or
        $report.restoreResult -ne 'PENDING' -or $report.oracleBackupId -or
        $report.snapshotSha256 -ne (Get-FileHash -LiteralPath $snapshot -Algorithm SHA256).Hash) {
        throw 'El snapshot real no coincide con el inventario preliminar.'
    }
    [pscustomobject]@{ test='RAFT-DOCKER-REAL-PASS'; bytes=(Get-Item -LiteralPath $snapshot).Length;
        sha256=$report.snapshotSha256; state=$report.state; copies=$report.copies; revocation='CLI_SUCCESS' }
} finally {
    $testKey.Dispose()
    if ($containerCreated) { docker rm -f $name | Out-Null }
    if ($networkCreated) { docker network rm $network | Out-Null }
    $resolved = (Get-Item -LiteralPath $base).FullName
    if ($resolved -eq $base -and $name -match '^unijud-raft-test-[0-9a-f]{32}$' -and
        (Split-Path $resolved) -eq [IO.Path]::GetTempPath().TrimEnd([IO.Path]::DirectorySeparatorChar)) {
        Remove-Item -LiteralPath $resolved -Recurse -Force
    }
}
