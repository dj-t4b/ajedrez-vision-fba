# Detiene el sistema y revierte lo que abrió iniciar.ps1: apaga los contenedores (los datos de MySQL se
# conservan), borra la regla del firewall y devuelve cada red a la categoría que tenía antes.
$ErrorActionPreference = 'Continue'

$admin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
    [Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $admin) {
    Start-Process powershell -Verb RunAs -ArgumentList "-NoProfile -ExecutionPolicy Bypass -NoExit -File `"$PSCommandPath`""
    exit
}
Set-Location $PSScriptRoot

& docker compose --profile internet down
Remove-NetFirewallRule -DisplayName 'Ajedrez FBA 8080' -ErrorAction SilentlyContinue

$estadoRed = Join-Path $PSScriptRoot '.estado-red.json'
if (Test-Path $estadoRed) {
    foreach ($red in @(Get-Content $estadoRed -Raw | ConvertFrom-Json)) {
        if (Get-NetConnectionProfile -InterfaceAlias $red.Interfaz -ErrorAction SilentlyContinue) {
            Set-NetConnectionProfile -InterfaceAlias $red.Interfaz -NetworkCategory $red.Categoria
        }
    }
    Remove-Item $estadoRed
}
Write-Host 'Sistema detenido: el puerto 8080 está cerrado y las redes quedaron como estaban.' -ForegroundColor Green
