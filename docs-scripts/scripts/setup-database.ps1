$Container = if ($env:POSTGRES_CONTAINER) { $env:POSTGRES_CONTAINER } else { "postgres_db" }
$Database = if ($env:POSTGRES_DB) { $env:POSTGRES_DB } else { "lost_find_db" }
$User = if ($env:POSTGRES_USER) { $env:POSTGRES_USER } else { "myuser" }

docker version *> $null
if ($LASTEXITCODE -ne 0) {
    throw "Docker is not available. Install Docker Desktop and start it."
}

$running = docker ps --format "{{.Names}}" | Where-Object { $_ -eq $Container }
if (-not $running) {
    throw "PostgreSQL container '$Container' is not running."
}

$databaseExists = docker exec $Container psql -U $User -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname='$Database'"
if ($databaseExists -ne "1") {
    docker exec $Container psql -U $User -d postgres -c "CREATE DATABASE $Database OWNER $User"
    if ($LASTEXITCODE -ne 0) {
        throw "Could not create database '$Database'."
    }
}

$schemaPath = Join-Path $PSScriptRoot "..\src\main\resources\schema.sql"
$containerSchema = "/tmp/lost-find-schema.sql"
docker cp $schemaPath "$Container`:$containerSchema"
docker exec $Container psql -U $User -d $Database -f $containerSchema
docker exec $Container rm -f $containerSchema

Write-Host "Database '$Database' is ready."
