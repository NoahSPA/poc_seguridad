#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet('Docker','Local')][string]$Mode,
    [switch]$SkipBuild
)
& "$PSScriptRoot/../start.ps1" -Mode $Mode -Component Backend -SkipBuild:$SkipBuild
