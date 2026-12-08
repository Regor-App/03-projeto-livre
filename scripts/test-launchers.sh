#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
javac -encoding UTF-8 --release 21 -d "$classes" src/launcher/DownloadLauncher.java src/launcher/ReleaseCatalog.java src/launcher/UniversalLauncher.java src/launcher/LauncherSmokeTest.java
java -Djava.awt.headless=true -cp "$classes" LauncherSmokeTest
