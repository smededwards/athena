#!/usr/bin/env python3
"""Check that visible Markdown headings use Title Case."""

import os
from pathlib import Path
import re
import sys


ROOT = Path("/Users/smededwards/Obsidian/Cerebrum")
WORD = re.compile(r"([A-Za-z][A-Za-z0-9]*(?:[./'][A-Za-z0-9]+)*)")
PROTECTED = re.compile(r"(`[^`]*`|\{\{[^}]*\}\})")
LINK = re.compile(r"\[([^\]]+)\]\(([^)]+)\)")
HEADING = re.compile(r"^\s{0,3}#{1,6}\s+(.*)$")


def title_word(match: re.Match[str]) -> str:
    word = match.group(0)
    if word == "-ing" or word.isupper() or any(char.isupper() for char in word[1:]):
        return word
    return word[0].upper() + word[1:].lower()


def title_case_visible(text: str) -> str:
    text = LINK.sub(
        lambda match: f"[{title_case_visible(match.group(1))}]({match.group(2)})",
        text,
    )
    pieces = PROTECTED.split(text)
    for index in range(0, len(pieces), 2):
        pieces[index] = WORD.sub(title_word, pieces[index])
    return "".join(pieces)


def markdown_files(paths: list[str] | None = None) -> list[Path]:
    def belongs_to_nested_repository(path: Path) -> bool:
        parent = path.parent
        while parent != ROOT:
            if (parent / ".git").exists():
                return True
            parent = parent.parent
        return False

    if paths is not None:
        candidates = [ROOT / path for path in paths]
    else:
        candidates = list(ROOT.rglob("*.md"))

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
    errors: list[str] = []
    in_frontmatter = False
    in_fence = False

    for line_number, line in enumerate(path.read_text().splitlines(), start=1):
        if line_number == 1 and line.strip() == "---":
            in_frontmatter = True
            continue
        if in_frontmatter and line.strip() == "---":
            in_frontmatter = False
            continue
        if in_frontmatter or re.match(r"^\s*(```|~~~)", line):
            if not in_frontmatter:
                in_fence = not in_fence
            continue
        if in_fence:
            continue

        match = HEADING.match(line)
        if not match:
            continue

        heading = match.group(1)
        if heading != title_case_visible(heading):
            errors.append(
                f"{path.relative_to(ROOT)}:{line_number}: heading is not Title Case: {line}"
            )

    return errors


def main() -> int:
    global ROOT
    ROOT = Path(sys.argv[1] if len(sys.argv) > 1 else os.environ.get("CEREBRUM_VAULT", ROOT)).expanduser().resolve()
    if ROOT.name.casefold() != "cerebrum" or not ROOT.is_dir():
        print("Pass the live Cerebrum vault directory; archive and parent paths are rejected.", file=sys.stderr)
        return 2
    errors = [error for path in markdown_files() for error in check_file(path)]
    if errors:
        print("Markdown headings must use Title Case.")
        print("Fix the headings below:")
        print("\n".join(errors))
        return 1

    print("All Markdown headings use Title Case.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
