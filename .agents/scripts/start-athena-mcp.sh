#!/usr/bin/env bash
set -euo pipefail

ATHENA_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
export CEREBRUM_VAULT="${CEREBRUM_VAULT:-${HOME}/Obsidian/Cerebrum}"
exec python3 "$ATHENA_ROOT/.agents/scripts/athena_mcp.py"
