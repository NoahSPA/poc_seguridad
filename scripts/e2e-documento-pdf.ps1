#Requires -Version 5.1
[CmdletBinding()]
param(
    [string]$BaseUrl = 'https://127.0.0.1:8443',
    [string]$Container = 'unijud-app',
    [string]$Pdf = ''
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'totp-code.ps1')
$root = Split-Path -Parent $PSScriptRoot
$secrets = Join-Path $root '.poc\docker-secrets\sistema'
$out = Join-Path $root 'evidence\authorization\document-pdf-e2e'
New-Item -ItemType Directory -Force $out | Out-Null
if (-not $Pdf) { $Pdf = Join-Path $root 'doc_ejemplos\documento de prueba.pdf' }
if (-not (Test-Path -LiteralPath $Pdf)) { throw "No existe PDF: $Pdf" }
$cert = Join-Path $out 'localhost.pem'
$pem = (docker exec $Container cat /tmp/unijud-tls/localhost.pem | Out-String).Trim()
[IO.File]::WriteAllText($cert, $pem + "`n")
$originalHash = (Get-FileHash -LiteralPath $Pdf -Algorithm SHA256).Hash

function Secret([string]$name) { (Get-Content -LiteralPath (Join-Path $secrets $name) -Raw).Trim() }
function Api([string]$method, [string]$path, [string]$jar, [hashtable]$headers=@{}, [string]$body='', [string]$contentType='') {
    $args=@('--silent','--show-error','--cacert',$cert,'--cookie',$jar,'--cookie-jar',$jar,'-o','-', '-w',"`n__STATUS__:%{http_code}",'-X',$method,"$BaseUrl$path")
    foreach($key in $headers.Keys){$args += @('-H',"$key`: $($headers[$key])")}
    if($body){$args += @('--data-binary',$body); if($contentType){$args += @('-H',"Content-Type: $contentType")}}
    $raw=(& curl.exe @args | Out-String); $mark=$raw.LastIndexOf('__STATUS__:')
    @{Status=[int]$raw.Substring($mark+11).Trim(); Body=$raw.Substring(0,$mark).Trim()}
}
function Csrf([string]$jar){(Api GET '/api/v1/csrf' $jar).Body | ConvertFrom-Json}
function Login([string]$user,[string]$pwd,[string]$totp,[string]$jar){
    Remove-Item $jar -Force -ErrorAction SilentlyContinue
    $csrf=Csrf $jar; $otp=Get-UnijudTotpCode -EncodedSecret (Secret $totp)
    $form='username='+[uri]::EscapeDataString($user)+'&password='+[uri]::EscapeDataString((Secret $pwd))+'&otp='+$otp
    $r=Api POST '/api/v1/sesion' $jar @{ $csrf.headerName=$csrf.token } $form 'application/x-www-form-urlencoded'
    if($r.Status -ne 204){throw "Login $user falló: $($r.Status)"}
}
function CsrfPost([string]$jar,[string]$path,[string]$body){$c=Csrf $jar; Api POST $path $jar @{ $c.headerName=$c.token } $body 'application/json'}

$civil=Join-Path $out 'civil.jar'; $auditor=Join-Path $out 'auditor.jar'; $rit='C-310-2026'
Login 'lector-civil' 'POC_RESERVED_CIVIL_PASSWORD' 'POC_RESERVED_CIVIL_TOTP_SECRET' $civil
Login 'auditor-demo' 'POC_AUDITOR_PASSWORD' 'POC_AUDITOR_TOTP_SECRET' $auditor

$csrf=Csrf $civil
$uploadArgs=@('--silent','--show-error','--cacert',$cert,'--cookie',$civil,'--cookie-jar',$civil,'-H',"$($csrf.headerName): $($csrf.token)",'-F',"rit=$rit",'-F',"archivo=@$Pdf;type=application/pdf",'-o','-', '-w',"`n__STATUS__:%{http_code}","$BaseUrl/api/v1/modelo/documentos/archivo")
$uploadRaw=(& curl.exe @uploadArgs | Out-String); $mark=$uploadRaw.LastIndexOf('__STATUS__:'); $uploadStatus=[int]$uploadRaw.Substring($mark+11).Trim(); $uploadBody=$uploadRaw.Substring(0,$mark).Trim()
if($uploadStatus -ne 201){throw "Carga autorizada falló: $uploadStatus $uploadBody"}
$documentId=($uploadBody|ConvertFrom-Json).id

$list=Api GET "/api/v1/modelo/documentos?rit=$rit" $civil
$download=Api GET "/api/v1/modelo/documentos/$documentId/contenido" $civil
$visual=Api GET "/api/v1/modelo/documentos/$documentId/visualizacion" $civil
$decoded=[Convert]::FromBase64String(($download.Body|ConvertFrom-Json).contenidoBase64)
$returnedHash=([Security.Cryptography.SHA256]::Create().ComputeHash($decoded) | ForEach-Object ToString x2) -join ''
$csrfDenied=Csrf $auditor
$denyArgs=@('--silent','--show-error','--cacert',$cert,'--cookie',$auditor,'--cookie-jar',$auditor,'-H',"$($csrfDenied.headerName): $($csrfDenied.token)",'-F',"rit=$rit",'-F',"archivo=@$Pdf;type=application/pdf",'-o','-', '-w',"`n__STATUS__:%{http_code}","$BaseUrl/api/v1/modelo/documentos/archivo")
$denyRaw=(& curl.exe @denyArgs | Out-String); $denyMark=$denyRaw.LastIndexOf('__STATUS__:'); $denyUpload=[ordered]@{Status=[int]$denyRaw.Substring($denyMark+11).Trim(); Body=$denyRaw.Substring(0,$denyMark).Trim()}
$denyList=Api GET "/api/v1/modelo/documentos?rit=$rit" $auditor
$denyDownload=Api GET "/api/v1/modelo/documentos/$documentId/contenido" $auditor
$denyVisual=Api GET "/api/v1/modelo/documentos/$documentId/visualizacion" $auditor

$report=[ordered]@{ utc=[datetime]::UtcNow.ToString('o'); pdf=(Split-Path $Pdf -Leaf); pdfSha256=$originalHash; documentId=$documentId; uploadAuthorized=$uploadStatus; listAuthorized=$list.Status; downloadAuthorized=$download.Status; visualizeAuthorized=$visual.Status; downloadedSha256=$returnedHash; bytesMatch=($originalHash -eq $returnedHash); uploadDenied=$denyUpload.Status; listDenied=$denyList.Status; downloadDenied=$denyDownload.Status; visualizeDenied=$denyVisual.Status; deniedBodies=@($denyUpload.Body.Length,$denyList.Body.Length,$denyDownload.Body.Length,$denyVisual.Body.Length); oracleContainer=$Container }
$report | ConvertTo-Json | Set-Content -Encoding utf8 (Join-Path $out 'resultado.json')
$report | ConvertTo-Json
Remove-Item $civil,$auditor -Force -ErrorAction SilentlyContinue
