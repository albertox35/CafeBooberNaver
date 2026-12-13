#!/usr/bin/env bash
# Envoltura bash del descargador. Ej.: ./scripts/download_data.sh --state "Jalisco" --adb-push
set -euo pipefail
cd "$(dirname "$0")/.."
exec python3 scripts/download_data.py "$@"
