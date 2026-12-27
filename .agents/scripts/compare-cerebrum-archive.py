#!/usr/bin/env python3
"""Compare Markdown in a Cerebrum archive ZIP with a live vault, without extracting it."""

from __future__ import annotations

import argparse
from collections import Counter
import hashlib
import json
import os
import stat
from pathlib import Path
import sys
from zipfile import BadZipFile, ZipFile


def digest(stream) -> str:
    result = hashlib.sha256()
    for chunk in iter(lambda: stream.read(65536), b""):
        result.update(chunk)
    return result.hexdigest()


def archive_notes(archive: Path) -> dict[str, str]:
    with ZipFile(archive) as source:
        entries = source.infolist()
        names = []
        for entry in entries:
            name = entry.filename
            parts = name.rstrip("/").split("/")
            if name.startswith("/") or "\\" in name or any(part in {"", ".", ".."} for part in parts):
                raise ValueError(f"Unsafe ZIP path: {name!r}")
            if parts[0] != "__MACOSX":
                names.append((entry, parts))
        roots = {parts[0] for _, parts in names}
        if len(roots) != 1 or any(len(parts) == 1 and not entry.is_dir() for entry, parts in names):
            raise ValueError("ZIP must contain one vault directory")
        nested = {
            tuple(parts[1:parts.index(".git")])
            for _, parts in names if ".git" in parts[2:]
        }
        notes = {}
        for entry, parts in names:
            relative = parts[1:]
            if (entry.is_dir() or not relative or not relative[-1].lower().endswith(".md")
                    or any(part.startswith(".") for part in relative)
                    or any(tuple(relative[:len(prefix)]) == prefix for prefix in nested)):
                continue
            path = "/".join(relative)
            if stat.S_ISLNK(entry.external_attr >> 16):
                raise ValueError(f"Markdown symlink in ZIP: {path!r}")
            if path in notes:
                raise ValueError(f"Duplicate Markdown path: {path!r}")
            if entry.file_size > 16 * 1024 * 1024:
                raise ValueError(f"Markdown entry exceeds 16 MiB: {path!r}")
            with source.open(entry) as stream:
                notes[path] = digest(stream)
        return notes


def live_notes(vault: Path) -> dict[str, str]:
    if not vault.is_dir():
        raise ValueError("Live vault directory does not exist")
    notes = {}
    def fail(error: OSError) -> None:
        raise error

    for current, dirs, files in os.walk(vault, followlinks=False, onerror=fail):
        directory = Path(current)
        dirs[:] = [
            name for name in dirs
            if not name.startswith(".") and not (directory / name).is_symlink()
            and not (directory / name / ".git").exists()
        ]
        for name in files:
            path = directory / name
            if name.startswith(".") or path.suffix.lower() != ".md" or path.is_symlink():
                continue
            with path.open("rb") as stream:
                notes[path.relative_to(vault).as_posix()] = digest(stream)
    return notes


def compare(archived: dict[str, str], live: dict[str, str]) -> list[tuple[str, str, str | None]]:
    by_hash: dict[str, str] = {}
    for path in sorted(live):
        by_hash.setdefault(live[path], path)
    results = []
    for path, value in sorted(archived.items()):
        if live.get(path) == value:
            results.append(("same", path, None))
        elif path in live:
            results.append(("changed", path, None))
        elif value in by_hash:
            results.append(("same-content-elsewhere", path, by_hash[value]))
        else:
            results.append(("archive-only", path, None))
    return results


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path, help="ZIP containing one vault directory")
    parser.add_argument("vault", type=Path, help="Live vault directory")
    parser.add_argument("--details", action="store_true", help="List non-matching archive paths and exact content matches elsewhere")
    args = parser.parse_args()
    try:
        archived = archive_notes(args.archive)
        live = live_notes(args.vault)
        results = compare(archived, live)
    except (OSError, ValueError, BadZipFile, RuntimeError) as error:
        print(f"Comparison failed: {error}", file=sys.stderr)
        return 1
    counts = Counter(kind for kind, _, _ in results)
    for kind in ("same", "changed", "same-content-elsewhere", "archive-only"):
        print(f"{kind}: {counts[kind]}")
    print(f"live-only paths: {len(live.keys() - archived.keys())}")
    if args.details:
        for kind, path, match in results:
            if kind != "same":
                print(json.dumps({"status": kind, "archive": path, "live_match": match}, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
