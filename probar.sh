#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [ ! -d build ] || [ -z "$(find build -name '*.class' -print -quit 2>/dev/null)" ]; then
  ./compilar.sh
fi
java -cp "build:libs/*" parchis.pruebas.PruebasFase1
java -cp "build:libs/*" parchis.pruebas.PruebasFase2
java -cp "build:libs/*" parchis.pruebas.PruebasFase3
