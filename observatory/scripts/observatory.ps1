param(
  [Parameter(Mandatory = $true)]
  [ValidateSet("build", "update", "validate", "serve", "export", "test")]
  [string]$Command
)

$ErrorActionPreference = "Stop"
$observatory = Split-Path -Parent $PSScriptRoot
Set-Location $observatory

if ($Command -eq "test") {
  node --test tests/rules.test.mjs
  exit $LASTEXITCODE
}

node "scripts/$Command.mjs"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

if ($Command -eq "export") {
  $folder = Join-Path $observatory "export\unijud-observatory"
  $zip = Join-Path $observatory "export\unijud-observatory.zip"
  if (Test-Path $zip) { Remove-Item $zip -Force }
  Compress-Archive -Path $folder -DestinationPath $zip
  Write-Output "ZIP: $zip"
}
