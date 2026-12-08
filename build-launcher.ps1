param(
    [string]$Version = "v0.1.0"
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

if ($Version -notmatch '^[a-zA-Z0-9._-]+$') {
    throw "Versao invalida."
}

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

function Check-Exit {

    if ($LASTEXITCODE -ne 0) {
        throw "Falha ao gerar o pacote."
    }
}

$stage = Join-Path $PSScriptRoot "build-launcher"
$dist = Join-Path $PSScriptRoot "dist"

if (Test-Path $stage) {
    Remove-Item $stage -Recurse -Force
}

New-Item -ItemType Directory -Force $stage | Out-Null
New-Item -ItemType Directory -Force $dist | Out-Null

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

$platforms = @(
    "win",
    "mac",
    "mac-aarch64",
    "linux"
)

$repository = "https://github.com/Regor-App/03-projeto-livre"

$releaseProperties = @(
    "version=$Version",
    "baseUrl=$repository/releases/download/$Version"
)

Build-Maven -pl src/backend clean package

foreach ($platform in $platforms) {

    Write-Host "Gerando pacote para $platform..." -ForegroundColor Cyan

    Build-Maven -pl src/desktop "-Djavafx.platform=$platform" clean package

    $package = Join-Path $stage $platform
    $payload = Join-Path $package "payload"

    New-Item -ItemType Directory -Force $payload | Out-Null

    Copy-Item src\backend\target\regor-backend.jar `
        "$payload\backend.jar"

    Copy-Item src\desktop\target\Regor.jar `
        "$payload\$platform.jar"

    @"
SUPABASE_URL=$url
SUPABASE_PUBLISHABLE_KEY=$key
"@ | Set-Content "$package\regor.properties" -Encoding ASCII

    javac -encoding UTF-8 --release 21 `
        -d $package src\launcher\UniversalLauncher.java

    Check-Exit

    $output = Join-Path $dist "Regor-$platform.jar"

    jar --create --file $output `
        --main-class UniversalLauncher `
        -C $package .

    Check-Exit

    $hash = (Get-FileHash $output -Algorithm SHA256).Hash.ToLower()

    $releaseProperties += "sha.$platform=$hash"
}

$launcher = Join-Path $stage "bootstrap"

New-Item -ItemType Directory -Force $launcher | Out-Null

$releaseProperties |
    Set-Content "$launcher\release.properties" -Encoding ASCII

javac -encoding UTF-8 --release 21 `
    -d $launcher src\launcher\DownloadLauncher.java src\launcher\ReleaseCatalog.java

Check-Exit

jar --create `
    --file "$dist\RegorLauncher.jar" `
    --main-class DownloadLauncher `
    -C $launcher .

Check-Exit

Write-Host ""
Write-Host "Pacotes gerados com sucesso!" -ForegroundColor Green

Get-ChildItem $dist -Filter *.jar |
    Select-Object Name, @{
        Name = "Tamanho MB"
        Expression = {
            [math]::Round($_.Length / 1MB, 2)
        }
    }