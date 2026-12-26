$root = Resolve-Path (Join-Path $PSScriptRoot "..")
$env:GRADLE_USER_HOME = if ($env:GRADLE_USER_HOME) {
    $env:GRADLE_USER_HOME
} else {
    "C:\Sasha\vscode_workspace\.gradle"
}

Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$root'; .\gradlew.bat bootRun"
Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$root\frontend'; npm start"

Write-Host "Backend: http://localhost:8081"
Write-Host "Frontend: http://localhost:4200"
