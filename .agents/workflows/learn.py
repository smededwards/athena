"""Record a redacted workflow lesson for later validation."""
import argparse
import hashlib
import json
import re
from datetime import datetime, timezone
from pathlib import Path

BASE = Path(__file__).resolve().parent
KINDS = {"example", "link", "standard", "behaviour", "permission"}
WORKFLOWS = {"general", "development", "pull-requests", "writing", "design", "research", "security", "vault", "release", "career", "planning", "learning", "conversion"}


def record(workflow, kind, note, state):
    note = " ".join(note.split())
    if workflow not in WORKFLOWS or kind not in KINDS or not 8 <= len(note) <= 200:
        raise ValueError("Use a known workflow and kind, with a short redacted note.")
    if re.search(r"@|https?://|/Users/|-----BEGIN|(?:sk-|gh[pousr]_)[A-Za-z0-9_-]{20,}", note, re.I):
        raise ValueError("Remove personal data, links and credentials from the note.")
    key = hashlib.sha256(f"{workflow}\0{kind}\0{note}".encode()).hexdigest()
    state.mkdir(parents=True, exist_ok=True)
    ledger = state / "lessons.jsonl"
    if ledger.exists():
        for line in ledger.read_text().splitlines():
            if json.loads(line)["id"] == key:
                return {"id": key, "duplicate": True}
    event = {"id": key, "time": datetime.now(timezone.utc).isoformat(), "workflow": workflow,
             "kind": kind, "note": note, "requires_approval": kind not in {"example", "link"}}
    with ledger.open("a") as out:
        out.write(json.dumps(event) + "\n")
    return event


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--workflow", required=True, choices=sorted(WORKFLOWS))
    parser.add_argument("--kind", required=True, choices=sorted(KINDS))
    parser.add_argument("--note", required=True, help="Short redacted summary, never a transcript")
    args = parser.parse_args()
    try:
        print(json.dumps(record(args.workflow, args.kind, args.note, BASE / ".state")))
    except ValueError as exc:
        parser.error(str(exc))


if __name__ == "__main__":
    main()
