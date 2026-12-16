#Requires -Version 7.4
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("inventory", "diff", "generate", "validate", "seed", "verify", "publish", "status")]
    [string]$Command
)
$ErrorActionPreference = "Stop"
$cli = Join-Path $PSScriptRoot "data-governance/cli.mjs"
& node $cli $Command
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
