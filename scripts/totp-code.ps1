#Requires -Version 5.1
[CmdletBinding()]
param(
    [string]$SecretFile,
    [string]$Secret
)

$ErrorActionPreference = 'Stop'

function ConvertTo-UnijudBase32 {
    param([Parameter(Mandatory)][byte[]]$Bytes)
    $alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567'
    $builder = [System.Text.StringBuilder]::new()
    $buffer = 0
    $bits = 0
    foreach ($byte in $Bytes) {
        $buffer = ($buffer -shl 8) -bor $byte
        $bits += 8
        while ($bits -ge 5) {
            $bits -= 5
            $index = ($buffer -shr $bits) -band 31
            [void]$builder.Append($alphabet[$index])
            $buffer = $buffer -band ((1 -shl $bits) - 1)
        }
    }
    if ($bits -gt 0) {
        $index = ($buffer -shl (5 - $bits)) -band 31
        [void]$builder.Append($alphabet[$index])
    }
    return $builder.ToString()
}

function Get-UnijudTotpCode {
    param(
        [Parameter(Mandatory)][string]$EncodedSecret,
        [datetime]$Moment = [datetime]::UtcNow
    )
    $alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567'
    $normalized = $EncodedSecret.Trim().TrimEnd('=').ToUpperInvariant()
    if ([string]::IsNullOrWhiteSpace($normalized)) {
        throw 'El secreto TOTP está vacío.'
    }
    $buffer = 0
    $bits = 0
    $decoded = [System.Collections.Generic.List[byte]]::new()
    foreach ($character in $normalized.ToCharArray()) {
        $symbol = $alphabet.IndexOf($character)
        if ($symbol -lt 0) { throw 'El secreto TOTP no es Base32.' }
        $buffer = ($buffer -shl 5) -bor $symbol
        $bits += 5
        if ($bits -ge 8) {
            $bits -= 8
            $decoded.Add([byte](($buffer -shr $bits) -band 255))
            $buffer = $buffer -band ((1 -shl $bits) - 1)
        }
    }
    if ($decoded.Count -lt 16) { throw 'El secreto TOTP es demasiado corto.' }
    $step = [int64]([DateTimeOffset]$Moment).ToUnixTimeSeconds()
    $step = [math]::Floor($step / 30)
    $counter = [byte[]]::new(8)
    $value = $step
    for ($index = 7; $index -ge 0; $index--) {
        $counter[$index] = [byte]($value -band 255)
        $value = $value -shr 8
    }
    $hmac = [System.Security.Cryptography.HMACSHA1]::new($decoded.ToArray())
    try {
        $hash = $hmac.ComputeHash($counter)
    } finally {
        $hmac.Dispose()
    }
    $offset = $hash[$hash.Length - 1] -band 15
    $binary = (($hash[$offset] -band 127) -shl 24) -bor (($hash[$offset + 1] -band 255) -shl 16) `
        -bor (($hash[$offset + 2] -band 255) -shl 8) -bor ($hash[$offset + 3] -band 255)
    return ($binary % 1000000).ToString('000000')
}

if ($MyInvocation.InvocationName -eq '.') {
    return
}

if ($SecretFile) {
    $Secret = [System.IO.File]::ReadAllText((Resolve-Path -LiteralPath $SecretFile)).Trim()
}
if (-not $Secret) {
    throw 'Indica -SecretFile o -Secret.'
}
Write-Output (Get-UnijudTotpCode -EncodedSecret $Secret)
