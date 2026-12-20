#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
rm -rf build
mkdir -p build
javac -encoding UTF-8 -cp "libs/*" -d build $(find src -name '*.java')
echo "Compilacion OK -> build/"
