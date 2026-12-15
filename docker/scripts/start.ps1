#Requires -Version 7.4
[CmdletBinding()]
param([switch]$SkipBuild)
& "$PSScriptRoot/../../start.ps1" -Mode Docker -Component Backend -SkipBuild:$SkipBuild
