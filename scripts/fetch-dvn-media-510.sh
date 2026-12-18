#!/usr/bin/env bash
set -euo pipefail

# Historical entry point retained for CI compatibility. The exact six official
# DVN source images and three deterministic SIEGE treatments are now versioned
# in the project; do not refresh/reorder them from a live thumbnail endpoint.
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
python3 scripts/audit-dvn-source-media.py
