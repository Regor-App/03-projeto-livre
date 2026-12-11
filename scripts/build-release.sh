#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
version="${1:?Informe a tag vX.Y.Z}"
[[ "$version" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]
: "${SUPABASE_URL:?Configure SUPABASE_URL}"
: "${SUPABASE_PUBLISHABLE_KEY:?Configure SUPABASE_PUBLISHABLE_KEY}"
[[ "$SUPABASE_URL" =~ ^https://[a-zA-Z0-9.-]+$ && "$SUPABASE_PUBLISHABLE_KEY" =~ ^sb_publishable_[a-zA-Z0-9_-]+$ ]]
python3 - "$version" <<'PY'
import sys, xml.etree.ElementTree as ET
for p in ['pom.xml','src/backend/pom.xml','src/desktop/pom.xml']:
    version = ET.parse(p).getroot().find('{http://maven.apache.org/POM/4.0.0}version').text
    assert 'v'+version == sys.argv[1], (p, version)
PY
mkdir -p dist
if compgen -G 'dist/*.jar' > /dev/null; then
    echo "Remova os JARs antigos de dist antes de continuar."
    exit 1
fi
mvn -B -ntp -f src/backend/pom.xml clean verify
mvn -B -ntp -f src/desktop/pom.xml clean verify
python3 scripts/verify-artifacts.py
cp src/backend/target/regor-backend.jar dist/regor-backend.jar
cp src/desktop/target/Regor.jar dist/Regor.jar
(cd dist && sha256sum Regor.jar regor-backend.jar > SHA256SUMS && sha256sum -c SHA256SUMS)
