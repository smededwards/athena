#!/usr/bin/env python3
"""Check local Markdown and Obsidian links in the live Cerebrum vault."""

from __future__ import annotations

import re
import sys
from pathlib import Path
from urllib.parse import unquote, urlsplit

ROOT = Path(__file__).resolve().parents[2]
DEFAULT_VAULT = Path("/Users/smededwards/Obsidian/Cerebrum")
WIKILINK = re.compile(r"!?\[\[([^\]]+)\]\]")
MARKDOWN_LINK = re.compile(r"!?\[[^\]]*\]\(([^)]+)\)")
FENCED = re.compile(r"```.*?```|~~~.*?~~~", re.S)
SKIP_DIRS = {".git", ".obsidian", ".trash", ".codex-attachments", ".codex"}


def main() -> int:
    vault = Path(sys.argv[1]).expanduser().resolve() if len(sys.argv) > 1 else DEFAULT_VAULT.resolve()
    if vault.name.casefold() != "cerebrum" or not vault.is_dir():
        print("Pass the live Cerebrum vault directory; archive and parent paths are rejected.", file=sys.stderr)
        return 2

    files = sorted(path for path in vault.rglob("*.md")
                   if not any(part.casefold() in SKIP_DIRS for part in path.relative_to(vault).parts)
                   and not any(parent.is_symlink() for parent in path.parents if parent != vault.parent))
    by_stem: dict[str, list[Path]] = {}
    for path in files:
        by_stem.setdefault(path.stem.casefold(), []).append(path)
    errors: list[str] = []
    for source in files:
        body = FENCED.sub("", source.read_text(encoding="utf-8", errors="replace"))
        for match in WIKILINK.finditer(body):
            target = unquote(match.group(1).split("|", 1)[0].split("#", 1)[0].strip())
            if not target:
                continue
            if target.casefold().startswith("cerebrum/"):
                target = target[len("cerebrum/"):]
            if target.casefold() == "create a link":
                continue
            candidates = [vault / target, source.parent / target]
            if not Path(target).suffix:
                candidates.extend((vault / f"{target}.md", source.parent / f"{target}.md"))
            if "/" not in target:
                candidates.extend(by_stem.get(Path(target).stem.casefold(), []))
            if not any(path.exists() and path.resolve().is_relative_to(vault) for path in candidates):
                errors.append(f"{source.relative_to(vault)}: broken Obsidian link: {target}")
        for match in MARKDOWN_LINK.finditer(body):
            target = match.group(1).strip().strip("<>").split(maxsplit=1)[0]
            parsed = urlsplit(target)
            if parsed.scheme or parsed.netloc or not parsed.path:
                continue
            destination = (source.parent / unquote(parsed.path)).resolve()
            if not destination.is_relative_to(vault) or not destination.exists():
                errors.append(f"{source.relative_to(vault)}: broken Markdown link: {target}")

    if errors:
        print("\n".join(errors))
        return 1
    print(f"Local links resolve in {len(files)} Cerebrum Markdown files.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
