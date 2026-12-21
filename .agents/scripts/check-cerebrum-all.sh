#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
VAULT="${1:-${CEREBRUM_VAULT:-/Users/smededwards/Obsidian/Cerebrum}}"

python3 "$SCRIPT_DIR/check-cerebrum.py" "$VAULT"
python3 "$SCRIPT_DIR/check-cerebrum-links.py" "$VAULT"
python3 "$SCRIPT_DIR/check-markdown-headings.py" "$VAULT"
python3 "$SCRIPT_DIR/check-plain-text.py" "$VAULT"
