#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][uri]$Origin,
    [Parameter(Mandatory)][string]$CaFile,
    [Parameter(Mandatory)][string]$IssuerTokenFile,
    [Parameter(Mandatory)][string]$InboxDirectory
)

$ErrorActionPreference = 'Stop'
if (!$IsLinux -or !$Origin.IsAbsoluteUri -or $Origin.Scheme -ne 'https' -or
    $Origin.UserInfo -or $Origin.AbsolutePath -ne '/' -or $Origin.Query -or $Origin.Fragment) {
    throw 'Ejecutar en Linux mediante un origen HTTPS autorizado.'
}
$inbox = Get-Item -LiteralPath $InboxDirectory -Force
$credential = Get-Item -LiteralPath $IssuerTokenFile -Force
$ca = Get-Item -LiteralPath $CaFile -Force
if (!$inbox.PSIsContainer -or $credential.PSIsContainer -or $ca.PSIsContainer -or
    $inbox.LinkType -or $credential.LinkType -or $ca.LinkType -or
    $credential.Length -lt 10 -or $credential.Length -gt 4096 -or
    ([int][IO.File]::GetUnixFileMode($credential.FullName) -band 63) -ne 0 -or
    ([int][IO.File]::GetUnixFileMode($inbox.FullName) -band 63) -ne 0) {
    throw 'Validar los permisos, propietario y rutas del emisor y del buzón de entrega.'
}

$endpoint = [uri]::new($Origin, '/v1/auth/approle/role/unijud-app/secret-id')
$destination = Join-Path $inbox.FullName 'wrapped-secret-id'
$existing = Get-Item -LiteralPath $destination -Force -ErrorAction SilentlyContinue
if ($existing.LinkType -or $existing.PSIsContainer) { throw 'El buzón no contiene un archivo de entrega ordinario.' }
if ($existing -and ([DateTime]::UtcNow - $existing.LastWriteTimeUtc).TotalSeconds -lt 35) { return }

# Accept only the private CA supplied by the operator. Hostname checking remains
# part of SslStream validation; the container's global trust is left untouched.
$temporary = Join-Path $inbox.FullName ('.delivery-' + [guid]::NewGuid().ToString('N'))
$token = [IO.File]::ReadAllText($credential.FullName).Trim()
if ($token -cnotmatch '^[A-Za-z0-9._-]{10,1024}$') { throw 'Credencial de emisión inválida.' }
$managedCa = [Security.Cryptography.X509Certificates.X509Certificate2]::CreateFromPem([IO.File]::ReadAllText($ca.FullName))
$handler = [Net.Http.SocketsHttpHandler]::new()
$handler.AllowAutoRedirect = $false
$handler.UseProxy = $false
$handler.SslOptions.CertificateChainPolicy = [Security.Cryptography.X509Certificates.X509ChainPolicy]::new()
$handler.SslOptions.CertificateChainPolicy.TrustMode = [Security.Cryptography.X509Certificates.X509ChainTrustMode]::CustomRootTrust
$handler.SslOptions.CertificateChainPolicy.RevocationMode = [Security.Cryptography.X509Certificates.X509RevocationMode]::NoCheck
$handler.SslOptions.CertificateChainPolicy.DisableCertificateDownloads = $true
$null = $handler.SslOptions.CertificateChainPolicy.CustomTrustStore.Add($managedCa)
$handler.SslOptions.EnabledSslProtocols = [Security.Authentication.SslProtocols]::Tls12 -bor [Security.Authentication.SslProtocols]::Tls13
$client = [Net.Http.HttpClient]::new($handler)
$client.Timeout = [TimeSpan]::FromSeconds(8)
$client.MaxResponseContentBufferSize = 16384
$request = [Net.Http.HttpRequestMessage]::new([Net.Http.HttpMethod]::Post, $endpoint)
$request.Content = [Net.Http.StringContent]::new('{}', [Text.Encoding]::UTF8, 'application/json')
$request.Headers.Add('X-Vault-Token', $token)
$request.Headers.Add('X-Vault-Wrap-TTL', '60s')
$response = $null
try {
    $response = $client.SendAsync($request).GetAwaiter().GetResult()
    if (!$response.IsSuccessStatusCode) { throw 'La emisión delegada fue rechazada.' }
    $payload = ConvertFrom-Json $response.Content.ReadAsStringAsync().GetAwaiter().GetResult() -AsHashtable
    $wrapped = $payload.wrap_info.token
    if ($payload.wrap_info.creation_path -cne $endpoint.AbsolutePath.Substring(4) -or $payload.wrap_info.ttl -ne 60 -or
        $wrapped -cnotmatch '^[A-Za-z0-9._-]{10,1024}$' -or $payload.data -or $payload.auth) {
        throw 'La respuesta del emisor no corresponde al SecretID envuelto.'
    }

    $options = [IO.FileStreamOptions]::new()
    $options.Mode = [IO.FileMode]::CreateNew
    $options.Access = [IO.FileAccess]::Write
    $options.UnixCreateMode = [IO.UnixFileMode]'UserRead, UserWrite'
    $stream = [IO.FileStream]::new($temporary, $options)
    try {
        $bytes = [Text.Encoding]::ASCII.GetBytes($wrapped)
        try { $stream.Write($bytes); $stream.Flush($true) }
        finally { [Array]::Clear($bytes) }
    } finally {
        $stream.Dispose()
    }
    [IO.File]::Move($temporary, $destination, $true)
} catch {
    throw 'No se pudo publicar una credencial AppRole envuelta.'
} finally {
    $token = $null
    $wrapped = $null
    $payload = $null
    $request.Dispose()
    if ($response) { $response.Dispose() }
    $client.Dispose()
    $managedCa.Dispose()
    [IO.File]::Delete($temporary)
}
