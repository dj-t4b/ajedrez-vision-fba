# Inicia el sistema para una demo: abre la red local solo mientras corre, levanta WildFly + MySQL
# y (salvo -SinInternet) un túnel de Cloudflare con una dirección pública temporal https://….trycloudflare.com
# Uso:  clic derecho > Ejecutar con PowerShell   o   powershell -ExecutionPolicy Bypass -File iniciar.ps1 [-SinInternet]
# Al terminar la demo:  detener.ps1  (cierra el puerto y deja la red como estaba)
param([switch]$SinInternet)
$ErrorActionPreference = 'Stop'

# 0. Permisos de administrador (para el firewall y la categoría de la red)
$admin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
    [Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $admin) {
    $extra = if ($SinInternet) { '-SinInternet' } else { '' }
    Start-Process powershell -Verb RunAs -ArgumentList "-NoProfile -ExecutionPolicy Bypass -NoExit -File `"$PSCommandPath`" $extra"
    exit
}
Set-Location $PSScriptRoot
$regla = 'Ajedrez FBA 8080'
$estadoRed = Join-Path $PSScriptRoot '.estado-red.json'

# 1. Docker Desktop encendido
& docker info *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host 'Iniciando Docker Desktop…'
    Start-Process "$env:ProgramFiles\Docker\Docker\Docker Desktop.exe"
    do { Start-Sleep 5; & docker info *> $null } until ($LASTEXITCODE -eq 0)
}

# 2. Red local: se guarda cómo estaba y las redes públicas pasan a privadas mientras dure la demo
$perfiles = @(Get-NetConnectionProfile)
if (-not (Test-Path $estadoRed)) {
    $perfiles | ForEach-Object { [pscustomobject]@{ Interfaz = $_.InterfaceAlias; Categoria = "$($_.NetworkCategory)" } } |
        ConvertTo-Json | Set-Content $estadoRed -Encoding utf8
}
$perfiles | Where-Object { "$($_.NetworkCategory)" -eq 'Public' } | ForEach-Object {
    Set-NetConnectionProfile -InterfaceAlias $_.InterfaceAlias -NetworkCategory Private
}

# 3. Puerto 8080 abierto solo en redes privadas, solo mientras corre el sistema
if (-not (Get-NetFirewallRule -DisplayName $regla -ErrorAction SilentlyContinue)) {
    New-NetFirewallRule -DisplayName $regla -Direction Inbound -Protocol TCP -LocalPort 8080 -Action Allow -Profile Private | Out-Null
}

# 4. IP del PC en la red local: es la dirección de respaldo que va en el QR de los celulares
$ip = (Get-NetIPConfiguration | Where-Object { $_.IPv4DefaultGateway -and $_.NetAdapter.Status -eq 'Up' } |
    Select-Object -First 1).IPv4Address.IPAddress
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
$local = "http://${ip}:8080/ajedrez"
(Get-Content .env) -replace '^SERVIDOR_PUBLICO=.*', "SERVIDOR_PUBLICO=$local" | Set-Content .env -Encoding utf8

# 5. WildFly + MySQL (+ túnel)
if ($SinInternet) { & docker compose up -d } else { & docker compose --profile internet up -d }
Write-Host 'Esperando a WildFly (la primera vez tarda unos minutos)…'
do { Start-Sleep 5; try { $ok = (Invoke-WebRequest "http://localhost:8080/ajedrez/api/v1/health" -UseBasicParsing -TimeoutSec 5).StatusCode -eq 200 } catch { $ok = $false } } until ($ok)

$internet = $null
if (-not $SinInternet) {
    for ($i = 0; $i -lt 30 -and -not $internet; $i++) {
        $m = (& docker compose --profile internet logs tunel 2>&1 | Out-String) | Select-String -Pattern 'https://[a-z0-9-]+\.trycloudflare\.com'
        if ($m) { $internet = $m.Matches[-1].Value } else { Start-Sleep 2 }
    }
}

Write-Host ''
Write-Host '=== Sistema en marcha ===' -ForegroundColor Green
if ($internet) { Write-Host "Internet (jurado y celulares): $internet/ajedrez/" -ForegroundColor Cyan }
Write-Host "Red local (respaldo):          $local/"
Write-Host "Swagger:                       http://localhost:8080/ajedrez/swagger-ui.html"
Write-Host 'Para terminar: detener.ps1'
Start-Process ($(if ($internet) { "$internet/ajedrez/panel" } else { 'http://localhost:8080/ajedrez/panel' }))
