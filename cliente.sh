#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [ ! -d build ] || [ -z "$(find build -name '*.class' -print -quit 2>/dev/null)" ]; then
  ./compilar.sh
fi
exec java -cp "build:libs/*" parchis.app.LauncherLwjgl3 --cliente "$@"
