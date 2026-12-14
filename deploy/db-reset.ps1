# Rebuild every local development datastore from scratch:
#   MySQL        -> drop/create the `memo` schema and re-apply docs/sql/schema.sql
#   Redis        -> FLUSHALL (sessions, verification codes, caches)
#   Elasticsearch-> drop the note search index (the backend recreates it on demand)
#   Milvus       -> drop the vector collection (the backend recreates it on demand)
#
# Usage:  powershell -NoProfile -ExecutionPolicy Bypass -File deploy/db-reset.ps1 [-Force]
# WARNING: this deletes all local application data.
[CmdletBinding()]
param(
    [switch]$Force
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$envPath = Join-Path $root 'deploy/.env'
if (-not (Test-Path $envPath)) {
    Copy-Item (Join-Path $root 'deploy/.env.example') $envPath
    Write-Host '[db-reset] deploy/.env created from .env.example'
}

$settings = @{}
Get-Content $envPath | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        $settings[$matches[1]] = $matches[2].Trim()
    }
}

function SettingOrDefault([string]$Key, [string]$Default) {
    if ($settings.ContainsKey($Key) -and $settings[$Key]) { return $settings[$Key] }
    return $Default
}

$dbName = SettingOrDefault 'MYSQL_DATABASE' 'memo'
$rootPassword = SettingOrDefault 'MYSQL_ROOT_PASSWORD' 'root'
$esPort = SettingOrDefault 'ES_PORT' '9200'
$esIndex = SettingOrDefault 'ES_INDEX_NAME' 'note_search'
$milvusPort = SettingOrDefault 'MILVUS_PORT' '19530'
$milvusCollection = SettingOrDefault 'MILVUS_COLLECTION' 'memo_chunks'

if (-not $Force) {
    $answer = Read-Host "This deletes ALL data in '$dbName' (MySQL) plus Redis / Elasticsearch / Milvus state. Type REBUILD to continue"
    if ($answer -ne 'REBUILD') {
        Write-Host '[db-reset] aborted'
        return
    }
}

Write-Host '[db-reset] starting infrastructure ...'
docker compose -f deploy/docker-compose.yml --env-file deploy/.env up -d --wait mysql redis etcd minio milvus elasticsearch
if ($LASTEXITCODE -ne 0) { throw 'docker compose up failed' }

$mysqlId = (docker compose -f deploy/docker-compose.yml --env-file deploy/.env ps -q mysql).Trim()
$redisId = (docker compose -f deploy/docker-compose.yml --env-file deploy/.env ps -q redis).Trim()
if (-not $mysqlId) { throw 'MySQL container is not running' }

Write-Host "[db-reset] dropping and recreating MySQL database '$dbName' ..."
$recreate = 'DROP DATABASE IF EXISTS `{0}`; CREATE DATABASE `{0}` DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_general_ci;' -f $dbName
docker exec $mysqlId mysql -uroot "-p$rootPassword" -e $recreate
if ($LASTEXITCODE -ne 0) { throw 'failed to recreate database' }

Write-Host '[db-reset] applying docs/sql/schema.sql ...'
docker exec $mysqlId mysql -uroot "-p$rootPassword" -e 'SOURCE /docker-entrypoint-initdb.d/001-schema.sql'
if ($LASTEXITCODE -ne 0) { throw 'failed to apply schema.sql' }

$tableCount = (docker exec $mysqlId mysql -uroot "-p$rootPassword" -N -e ('SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = ''{0}''' -f $dbName)).Trim()
Write-Host "[db-reset] MySQL ready, $tableCount tables in '$dbName'"

Write-Host '[db-reset] flushing Redis ...'
if ($redisId) {
    docker exec $redisId redis-cli FLUSHALL | Out-Null
}

Write-Host '[db-reset] dropping Elasticsearch index and Milvus collection ...'
try {
    curl.exe -s -X DELETE "http://localhost:$esPort/$esIndex" | Out-Null
} catch {
    Write-Host '[db-reset] Elasticsearch not reachable, skipped'
}
try {
    $body = '{"collectionName":"' + $milvusCollection + '"}'
    curl.exe -s -X POST "http://localhost:$milvusPort/v2/vectordb/collections/drop" -H 'Content-Type: application/json' -d $body | Out-Null
} catch {
    Write-Host '[db-reset] Milvus not reachable, skipped'
}

Write-Host '[db-reset] done. The first account registered through the UI or /api/auth/register becomes ROLE_ADMIN.'
