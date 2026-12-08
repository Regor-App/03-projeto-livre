#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
version="${1:?Informe a tag vX.Y.Z}"
[[ "$version" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "Tag inválida"; exit 1; }
: "${SUPABASE_URL:?Configure SUPABASE_URL}"
: "${SUPABASE_PUBLISHABLE_KEY:?Configure SUPABASE_PUBLISHABLE_KEY}"
[[ "$SUPABASE_URL" =~ ^https://[a-zA-Z0-9.-]+$ && "$SUPABASE_PUBLISHABLE_KEY" =~ ^sb_publishable_[a-zA-Z0-9_-]+$ ]] || { echo "Configuração pública inválida"; exit 1; }
mkdir -p dist
# Never reuse stale packages from another release.
if compgen -G "dist/Regor*.jar" > /dev/null; then
  echo "dist contém JARs antigos. Mova-os antes de gerar uma release."
  exit 1
fi
stage=$(mktemp -d)
trap 'rm -rf "$stage"' EXIT
bash scripts/test-launchers.sh
mvn -B -ntp -pl src/backend clean verify
printf 'version=%s\n' "$version" > "$stage/release.properties"
for platform in win mac mac-aarch64 linux; do
  mvn -B -ntp -pl src/desktop "-Djavafx.platform=$platform" clean verify
  package="$stage/$platform"
  mkdir -p "$package/payload"
  cp src/backend/target/regor-backend.jar "$package/payload/backend.jar"
  cp src/desktop/target/Regor.jar "$package/payload/$platform.jar"
  printf 'SUPABASE_URL=%s\nSUPABASE_PUBLISHABLE_KEY=%s\n' "$SUPABASE_URL" "$SUPABASE_PUBLISHABLE_KEY" > "$package/regor.properties"
  javac -encoding UTF-8 --release 21 -d "$package" src/launcher/UniversalLauncher.java
  output="dist/Regor-$platform.jar"
  jar --create --file "$output" --main-class UniversalLauncher -C "$package" .
  listing=$(jar tf "$output")
  for entry in UniversalLauncher.class payload/backend.jar "payload/$platform.jar" regor.properties; do
    grep -Fxq "$entry" <<< "$listing" || { echo "Pacote incompleto: $output ($entry)"; exit 1; }
  done
  hash=$(sha256sum "$output" | cut -d ' ' -f 1)
  printf 'sha.%s=%s\n' "$platform" "$hash" >> "$stage/release.properties"
done
mkdir -p "$stage/bootstrap"
javac -encoding UTF-8 --release 21 -d "$stage/bootstrap" src/launcher/DownloadLauncher.java src/launcher/ReleaseCatalog.java
jar --create --file dist/RegorLauncher.jar --main-class DownloadLauncher -C "$stage/bootstrap" .
jar tf dist/RegorLauncher.jar > "$stage/launcher-entries.txt"
grep -Fxq DownloadLauncher.class "$stage/launcher-entries.txt"
grep -Fxq ReleaseCatalog.class "$stage/launcher-entries.txt"
cp "$stage/release.properties" dist/release.properties
(cd dist && sha256sum Regor*.jar > SHA256SUMS && sha256sum -c SHA256SUMS)
