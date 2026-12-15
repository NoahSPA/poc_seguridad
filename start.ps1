#Requires -Version 7.4
[CmdletBinding()]
param(
    [ValidateSet('Docker','Local')][string]$Mode,
    [ValidateSet('All','Backend','Frontend','Observatory')][string]$Component = 'All',
    [switch]$SkipBuild,
    [switch]$Help
)
if ($Help) {
    Write-Host '.\start.ps1 [-Mode Docker|Local] [-Component All|Backend|Frontend|Observatory] [-SkipBuild] [-Help]'
    return
}
if (!$Mode) {
    do { $answer = Read-Host '¿Desea levantar el proyecto utilizando Docker? [S/N]' } until ($answer -in 'S','N')
    $Mode = if ($answer -eq 'S') { 'Docker' } else { 'Local' }
}
& "$PSScriptRoot/scripts/runtime.ps1" -Action Start -Mode $Mode -Component $Component -SkipBuild:$SkipBuild
