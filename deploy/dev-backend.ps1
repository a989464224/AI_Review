# Start the Spring Boot backend against the local Docker infrastructure.
# Used by the IDEA run configuration "Backend (Maven 通用)" and by dev-up.ps1.
param(
    [int]$TimeoutSeconds = 180
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

function Wait-Port {
    param([string]$TargetHost, [int]$Port, [int]$Timeout)
    $deadline = (Get-Date).AddSeconds($Timeout)
    while ((Get-Date) -lt $deadline) {
        $client = New-Object System.Net.Sockets.TcpClient
        try {
            $client.Connect($TargetHost, $Port)
            return $true
        } catch {
            Start-Sleep -Milliseconds 1500
        } finally {
            $client.Dispose()
        }
    }
    return $false
}

Write-Host "[dev-backend] waiting for MySQL 127.0.0.1:3308 ..."
if (-not (Wait-Port -TargetHost '127.0.0.1' -Port 3308 -Timeout $TimeoutSeconds)) {
    throw 'MySQL on 3308 is not reachable. Run "Infra (Docker 基础设施)" first.'
}

Write-Host "[dev-backend] waiting for Redis 127.0.0.1:6379 ..."
if (-not (Wait-Port -TargetHost '127.0.0.1' -Port 6379 -Timeout $TimeoutSeconds)) {
    throw 'Redis on 6379 is not reachable. Run "Infra (Docker 基础设施)" first.'
}

Write-Host "[dev-backend] waiting for Kafka 127.0.0.1:9094 ..."
if (-not (Wait-Port -TargetHost '127.0.0.1' -Port 9094 -Timeout $TimeoutSeconds)) {
    throw 'Kafka on 9094 is not reachable. Run "Infra (Docker 基础设施)" first.'
}

# Keep values already exported by the caller; otherwise use the local Docker defaults.
if (-not $env:DB_URL) {
    $env:DB_URL = 'jdbc:mysql://localhost:3308/memo?useUnicode=true&characterEncoding=UTF-8&connectionTimeZone=Asia/Shanghai&forceConnectionTimeZoneToSession=true'
}
if (-not $env:DB_USERNAME) { $env:DB_USERNAME = 'memo' }
if (-not $env:DB_PASSWORD) { $env:DB_PASSWORD = 'memo' }
if (-not $env:REDIS_HOST) { $env:REDIS_HOST = 'localhost' }
if (-not $env:REDIS_PORT) { $env:REDIS_PORT = '6379' }
if (-not $env:KAFKA_BOOTSTRAP_SERVERS) { $env:KAFKA_BOOTSTRAP_SERVERS = 'localhost:9094' }
if (-not $env:MILVUS_HOST) { $env:MILVUS_HOST = 'localhost' }
if (-not $env:MILVUS_PORT) { $env:MILVUS_PORT = '19530' }
if (-not $env:ES_HOST) { $env:ES_HOST = 'localhost' }
if (-not $env:ES_PORT) { $env:ES_PORT = '9200' }
if (-not $env:AUTH_STORE) { $env:AUTH_STORE = 'redis' }
if (-not $env:SERVER_PORT) { $env:SERVER_PORT = '8080' }
if (-not $env:FRONTEND_BASE_URL) { $env:FRONTEND_BASE_URL = 'http://localhost:5173' }

Write-Host "[dev-backend] starting Spring Boot on port $env:SERVER_PORT ..."
Set-Location (Join-Path $root 'backend')
& .\mvnw.cmd spring-boot:run
exit $LASTEXITCODE
