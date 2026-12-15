#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet('Docker','Local')][string]$Mode,
    [ValidateSet('All','Backend','Frontend','Observatory')][string]$Component = 'All',
    [switch]$SkipBuild
)
& "$PSScriptRoot/scripts/runtime.ps1" -Action Restart -Mode $Mode -Component $Component -SkipBuild:$SkipBuild
