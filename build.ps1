$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
& mvn -B -f src/backend/pom.xml clean verify
if ($LASTEXITCODE -ne 0) { throw "Backend: build falhou." }
& mvn -B -f src/desktop/pom.xml clean verify
if ($LASTEXITCODE -ne 0) { throw "Desktop: build falhou." }
New-Item -ItemType Directory -Force dist | Out-Null
Copy-Item src/backend/target/regor-backend.jar dist/regor-backend.jar
Copy-Item src/desktop/target/Regor.jar dist/Regor.jar
