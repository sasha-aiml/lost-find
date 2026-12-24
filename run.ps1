$env:PORT = "3000"
$jar = "lib\postgresql-42.7.7.jar"
if (-not (Test-Path "build\com\lostfind\App.class")) {
  New-Item -ItemType Directory -Force build | Out-Null
  javac -cp $jar -d build src\main\java\com\lostfind\App.java
  if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
java -cp "build;$jar" com.lostfind.App
