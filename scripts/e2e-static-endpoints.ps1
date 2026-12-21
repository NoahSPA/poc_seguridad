$base = if ($env:UNIJUD_BASE_URL) { $env:UNIJUD_BASE_URL.TrimEnd('/') } else { 'https://localhost:4200' }
$routes = @('/', '/index.html', '/main.js', '/styles.css')
$results = foreach ($route in $routes) {
  $headers = Join-Path $env:TEMP ('unijud-static-' + [guid]::NewGuid() + '.headers')
  $body = Join-Path $env:TEMP ('unijud-static-' + [guid]::NewGuid() + '.body')
  try {
    $uri = "${base}${route}"
    $status = (& curl.exe -k -sS --max-time 10 -D $headers -o $body -w '%{http_code}' -- $uri).Trim()
    $headerMatch = Select-String -Path $headers -Pattern '^content-type:' -CaseSensitive:$false | Select-Object -First 1
    $contentType = if ($headerMatch) { $headerMatch.Line } else { '' }
    [pscustomobject]@{ route=$route; status=[int]$status; contentType=$contentType; bytes=(Get-Item $body).Length; result=if ($status -eq '200') {'PASS'} else {'FAIL'} }
  } catch {
    [pscustomobject]@{ route=$route; status=0; contentType=''; bytes=0; result="FAIL: $($_.Exception.Message)" }
  } finally {
    Remove-Item -LiteralPath $headers,$body -Force -ErrorAction SilentlyContinue
  }
}
$results | Format-Table -AutoSize
if (@($results | Where-Object result -ne 'PASS').Count -gt 0) { exit 1 }
