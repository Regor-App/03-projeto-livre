$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

$mvn = "E:\javinha\IntelliJ IDEA Community Edition 2025.2.6.3\plugins\maven\lib\maven3\bin\mvn.cmd"

if (!(Test-Path $mvn)) {
    throw "Maven nao encontrado."
}

function Build-Maven {
    & $mvn @args

    if ($LASTEXITCODE -ne 0) {
        throw "Falha na compilacao Maven."
    }
}

$stage = "$PSScriptRoot\build-universal"

if (Test-Path $stage) {
    Remove-Item $stage -Recurse -Force
}

New-Item -ItemType Directory -Force `
    "$stage\payload" | Out-Null

Build-Maven -pl src/backend clean package

Copy-Item src\backend\target\regor-backend.jar `
    "$stage\payload\backend.jar"

$platforms = @(
    "win",
    "mac",
    "mac-aarch64",
    "linux"
)

foreach ($platform in $platforms) {

    Write-Host "Compilando para $platform..."

    Build-Maven -pl src/desktop `
        "-Djavafx.platform=$platform" clean package

    Copy-Item src\desktop\target\Regor.jar `
        "$stage\payload\$platform.jar"
}

$url = $env:SUPABASE_URL
$key = $env:SUPABASE_PUBLISHABLE_KEY

if (!$url) {
    $url = Read-Host "URL do Supabase"
}

if (!$key) {
    $key = Read-Host "Chave Publishable do Supabase"
}

if (!$key.StartsWith("sb_publishable_")) {
    throw "Utilize somente a chave Publishable."
}

@"
SUPABASE_URL=$url
SUPABASE_PUBLISHABLE_KEY=$key
"@ | Set-Content "$stage\regor.properties" -Encoding ASCII

javac --release 21 -d $stage src\launcher\UniversalLauncher.java

if ($LASTEXITCODE -ne 0) {
    throw "Falha ao compilar o inicializador."
}

jar --create --file Regor.jar `
    --main-class UniversalLauncher `
    -C $stage .

if ($LASTEXITCODE -ne 0) {
    throw "Falha ao gerar o JAR."
}

Write-Host "Regor.jar gerado com sucesso!" -ForegroundColor Green