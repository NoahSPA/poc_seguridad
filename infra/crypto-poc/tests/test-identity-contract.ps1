#Requires -Version 7.4
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$root = Split-Path $PSScriptRoot
$image = 'quay.io/openbao/openbao@sha256:ba4b133eb9586630024e71a617e66f37f29cc3534cdd46a6233e098ceded8dc9'
$agent = [IO.File]::ReadAllText((Join-Path $root 'config/app-agent.hcl')).
    Replace('https://openbao:8200', 'https://localhost:8200').
    Replace('/tls/ca.pem', '/tmp/bao-probe/vault-ca.pem').
    Replace('/run/unijud-openbao', '/tmp/runtime')
$shell = [IO.File]::ReadAllText((Join-Path $PSScriptRoot 'identity-contract.sh')).
    Replace('@AGENT_CONFIGURATION@', $agent.TrimEnd()).
    Replace('@APP_POLICY@', [IO.File]::ReadAllText((Join-Path $root 'policies/app.hcl')).TrimEnd()).
    Replace('@RENEW_POLICY@', [IO.File]::ReadAllText((Join-Path $root 'policies/app-renewal.hcl')).TrimEnd()).
    Replace('@ISSUER_POLICY@', [IO.File]::ReadAllText((Join-Path $root 'policies/app-secret-id-issuer.hcl')).TrimEnd()).
    Replace("`r`n", "`n")
$shell | docker run --rm -i --pull=never --network none --read-only --log-driver none --cap-drop ALL `
    --security-opt no-new-privileges --tmpfs /tmp:rw,noexec,nosuid,nodev --entrypoint /bin/sh $image -s
