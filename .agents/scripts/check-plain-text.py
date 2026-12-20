#!/usr/bin/env python3
"""Reject typographic and decorative characters that do not belong in vault text."""

import os
from pathlib import Path
import sys


ROOT = Path("/Users/smededwards/Obsidian/Cerebrum")

# Keep ordinary language characters such as £ and accented names. Current
# Cerebrum also uses em dashes and middle dots intentionally, so preserve both.
FORBIDDEN = {
    chr(code)
    for code in (
        0x2013,
        0x2018,
        0x2019,
        0x201C,
        0x201D,
        0x2500,
        0x251C,
        0x2514,
        0x2192,
        0x2195,
        0x00A7,
        0x00B2,
        0x1F680,
        0x1F4A1,
    )
}


def belongs_to_nested_repository(path: Path) -> bool:
    parent = path.parent
    while parent != ROOT:
        if (parent / ".git").exists():
            return True
        parent = parent.parent
    return False


def text_files(paths: list[str] | None = None) -> list[Path]:
    candidates = [ROOT / path for path in paths] if paths else list(ROOT.rglob("*"))
    return sorted(
        path
        for path in candidates
        if path.is_file()
        and ".git" not in path.parts
        and ".codex" not in path.parts
        and not path.is_symlink()
        and not any(part.casefold() in {".obsidian", ".trash", ".codex", ".agents"} for part in path.relative_to(ROOT).parts)
        and not belongs_to_nested_repository(path)
    )


def check_file(path: Path) -> list[str]:
    try:
        content = path.read_text()
    except UnicodeDecodeError:
        return []

    errors = []
    for line_number, line in enumerate(content.splitlines(), start=1):
        found = sorted({character for character in line if character in FORBIDDEN})
        if found:
            codepoints = ", ".join(f"U+{ord(character):04X}" for character in found)
            errors.append(f"{path.relative_to(ROOT)}:{line_number}: forbidden characters: {codepoints}")
    return errors


def main() -> int:
    global ROOT
    ROOT = Path(sys.argv[1] if len(sys.argv) > 1 else os.environ.get("CEREBRUM_VAULT", ROOT)).expanduser().resolve()
    if ROOT.name.casefold() != "cerebrum" or not ROOT.is_dir():
        print("Pass the live Cerebrum vault directory; archive and parent paths are rejected.", file=sys.stderr)
        return 2
    errors = [error for path in text_files() for error in check_file(path)]
    if errors:
        print("Vault text contains forbidden typographic or decorative characters.")
        print("Use plain ASCII punctuation and replace the characters below:")
        print("\n".join(errors))
        return 1

    print("Vault text uses the accepted punctuation set.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
