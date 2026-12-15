$ErrorActionPreference = 'Stop'
$directory = Join-Path $PSScriptRoot '../../../.poc/crypto-openbao/tls'
if ((Test-Path $directory) -and (Get-ChildItem -Force $directory)) {
    $caPath = Join-Path $directory 'ca.pem'
    $certificatePath = Join-Path $directory 'server.pem'
    $keyPath = Join-Path $directory 'server-key.pem'
    if (-not (Test-Path -LiteralPath $caPath -PathType Leaf) -or
        -not (Test-Path -LiteralPath $certificatePath -PathType Leaf) -or
        -not (Test-Path -LiteralPath $keyPath -PathType Leaf)) {
        throw 'La identidad TLS existente está incompleta. Conserva los archivos y revisa la recuperación antes de continuar.'
    }
    $issuer = [Security.Cryptography.X509Certificates.X509Certificate2]::CreateFromPem([IO.File]::ReadAllText($caPath))
    $certificate = [Security.Cryptography.X509Certificates.X509Certificate2]::CreateFromPemFile($certificatePath, $keyPath)
    $chain = [Security.Cryptography.X509Certificates.X509Chain]::new()
    try {
        $chain.ChainPolicy.TrustMode = [Security.Cryptography.X509Certificates.X509ChainTrustMode]::CustomRootTrust
        $null = $chain.ChainPolicy.CustomTrustStore.Add($issuer)
        $chain.ChainPolicy.RevocationMode = [Security.Cryptography.X509Certificates.X509RevocationMode]::NoCheck
        $san = @($certificate.Extensions | Where-Object { $_.Oid.Value -eq '2.5.29.17' })
        $names = if ($san.Count -eq 1) {
            [Security.Cryptography.X509Certificates.X509SubjectAlternativeNameExtension]::new($san[0].RawData, $san[0].Critical).EnumerateDnsNames()
        } else { @() }
        if (-not $chain.Build($certificate) -or 'openbao' -cnotin $names -or -not $certificate.HasPrivateKey) {
            throw 'La identidad TLS existente no superó la validación de certificado, CA, clave o nombre openbao.'
        }
        Write-Host "Identidad TLS existente válida hasta $($certificate.NotAfter.ToUniversalTime().ToString('u')). Se reutiliza."
        return
    } finally {
        $chain.Dispose()
        $certificate.Dispose()
        $issuer.Dispose()
    }
}
New-Item -Force -ItemType Directory -Path $directory | Out-Null
$caKey = [Security.Cryptography.RSA]::Create(3072)
$serverKey = [Security.Cryptography.RSA]::Create(3072)
try {
    $sha = [Security.Cryptography.HashAlgorithmName]::SHA256
    $padding = [Security.Cryptography.RSASignaturePadding]::Pkcs1
    $ca = [Security.Cryptography.X509Certificates.CertificateRequest]::new('CN=UNIJUD Crypto PoC CA', $caKey, $sha, $padding)
    $ca.CertificateExtensions.Add([Security.Cryptography.X509Certificates.X509BasicConstraintsExtension]::new($true,$false,0,$true))
    $ca.CertificateExtensions.Add([Security.Cryptography.X509Certificates.X509KeyUsageExtension]::new('KeyCertSign,CrlSign',$true))
    $now = [DateTimeOffset]::UtcNow
    $issuer = $ca.CreateSelfSigned($now.AddMinutes(-5), $now.AddDays(90))
    $server = [Security.Cryptography.X509Certificates.CertificateRequest]::new('CN=openbao',$serverKey,$sha,$padding)
    $san = [Security.Cryptography.X509Certificates.SubjectAlternativeNameBuilder]::new()
    $san.AddDnsName('openbao')
    $server.CertificateExtensions.Add($san.Build())
    $server.CertificateExtensions.Add([Security.Cryptography.X509Certificates.X509BasicConstraintsExtension]::new($false,$false,0,$true))
    $oids = [Security.Cryptography.OidCollection]::new()
    $null = $oids.Add([Security.Cryptography.Oid]::new('1.3.6.1.5.5.7.3.1'))
    $server.CertificateExtensions.Add([Security.Cryptography.X509Certificates.X509EnhancedKeyUsageExtension]::new(
        $oids, $false))
    $leaf = $server.Create($issuer,$now.AddMinutes(-1),$now.AddDays(30),[Security.Cryptography.RandomNumberGenerator]::GetBytes(16))
    foreach ($entry in @(@('ca.pem',$issuer.ExportCertificatePem()),@('server.pem',$leaf.ExportCertificatePem()),@('server-key.pem',$serverKey.ExportPkcs8PrivateKeyPem()))) {
        $path = Join-Path $directory $entry[0]
        if (!$IsWindows) { [IO.File]::Create($path).Dispose(); & chmod 600 $path }
        [IO.File]::WriteAllText($path,$entry[1])
    }
} finally { $caKey.Dispose(); $serverKey.Dispose() }

