$Container = if ($env:POSTGRES_CONTAINER) { $env:POSTGRES_CONTAINER } else { "postgres_db" }
$Database = if ($env:POSTGRES_DB) { $env:POSTGRES_DB } else { "lost_find_db" }
$User = if ($env:POSTGRES_USER) { $env:POSTGRES_USER } else { "myuser" }

docker version *> $null
if ($LASTEXITCODE -ne 0) {
    throw "Docker is not available."
}

$running = docker ps --format "{{.Names}}" | Where-Object { $_ -eq $Container }
if (-not $running) {
    throw "PostgreSQL container '$Container' is not running."
}

$seedPath = Join-Path $PSScriptRoot "..\src\main\resources\sample-data.sql"
$containerSeed = "/tmp/lost-find-sample-data.sql"
docker cp $seedPath "$Container`:$containerSeed"
docker exec $Container psql -v ON_ERROR_STOP=1 -U $User -d $Database -f $containerSeed
docker exec $Container rm -f $containerSeed

Write-Host "Sample data seeded into '$Database'."
Write-Host "Student password: student123"
Write-Host "Admin password: admin123"
