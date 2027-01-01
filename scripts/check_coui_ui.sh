#!/usr/bin/env bash
# COUI code must stay independent of Material and the M3E layer.
set -euo pipefail
DIR="app/src/main/kotlin/app/spectra/tweaker/ui/coui"
if grep -rnE "androidx\.compose\.material|ui\.m3e|SpectraExpressiveTheme" "$DIR"; then
  echo "COUI independence check FAILED."
  exit 1
fi
echo "COUI independence check PASSED."
