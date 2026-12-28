#!/usr/bin/env python3
"""Check Cerebrum record metadata, local Markdown links, and Base README filters."""

from __future__ import annotations

import argparse
import os
import re
import subprocess
import sys
from pathlib import Path
from urllib.parse import unquote, urlsplit

STATUSES = {"active", "paused", "completed", "archived"}
PRIORITIES = {"critical", "high", "medium", "low"}
SKIP_DIRS = {".git", ".obsidian", ".codex-attachments", ".trash", "cerebrum-arc", "templates"}
FRONTMATTER = re.compile(r"\A---\s*\n(.*?)\n---\s*(?:\n|\Z)", re.S)
WIKILINK = re.compile(r"!?\[\[([^\]]+)\]\]")
MARKDOWN_LINK = re.compile(r"!?\[[^\]]*\]\(([^)]+)\)")
FENCED = re.compile(r"```.*?```|~~~.*?~~~", re.S)


def frontmatter(text: str) -> tuple[dict[str, str], str]:
    match = FRONTMATTER.match(text)
    if not match:
        return {}, text
    fields = {}
    for line in match.group(1).splitlines():
        item = re.match(r"^([A-Za-z_][\w-]*):\s*(.*?)\s*$", line)
        if item:
            fields[item.group(1)] = item.group(2).strip().strip("'\"")
    return fields, text[match.end():]


def nonempty(fields: dict[str, str], key: str) -> bool:
    return fields.get(key, "").strip().casefold() not in {"", "null", "~"}


def markdown_files(root: Path) -> list[Path]:
    files = []
    for current, dirs, names in os.walk(root, followlinks=False):
        current_path = Path(current)
        dirs[:] = [name for name in dirs if name.casefold() not in SKIP_DIRS
                   and not (current_path / name).is_symlink()]
        files.extend(current_path / name for name in names
                     if name.lower().endswith(".md") and not (current_path / name).is_symlink())
    return sorted(files)


def base_files(root: Path) -> list[Path]:
    files = []
    for current, dirs, names in os.walk(root, followlinks=False):
        current_path = Path(current)
        dirs[:] = [name for name in dirs if name.casefold() not in SKIP_DIRS
                   and not (current_path / name).is_symlink()]
        files.extend(current_path / name for name in names
                     if name.lower().endswith(".base") and not (current_path / name).is_symlink())
    return sorted(files)


def inside_root(path: Path, root: Path) -> bool:
    try:
        path.resolve().relative_to(root)
        return True
    except ValueError:
        return False


def resolve_wikilink(target: str, source: Path, root: Path, by_stem: dict[str, list[Path]]) -> bool:
    target = target.split("|", 1)[0].split("#", 1)[0].strip()
    if not target:
        return True
    if target.casefold().startswith("cerebrum/"):
        target = target[len("cerebrum/"):]
    if target.casefold() == "create a link":
        return True
    target = unquote(target)
    repo_root = next((parent for parent in source.parents
                      if parent != root and (parent / ".git").exists()), None)
    bases = [root, source.parent]
    if repo_root:
        bases.append(repo_root)
    direct = [base / target for base in bases]
    if not Path(target).suffix:
        direct.extend(base / f"{target}.md" for base in bases)
    if "/" not in target and "\\" not in target:
        direct.extend(by_stem.get(Path(target).stem.casefold(), []))
    return any(p.exists() and inside_root(p, root) for p in direct)


def resolve_markdown_link(target: str, source: Path, root: Path) -> bool:
    target = target.strip().strip("<>")
    parsed = urlsplit(target)
    if parsed.scheme or parsed.netloc or not parsed.path:
        return True
    path = Path(unquote(parsed.path))
    resolved = (source.parent / path).resolve()
    return inside_root(resolved, root) and resolved.exists()

def new_pointer_notes(root: Path, base_ref: str) -> list[Path]:
    """Find new pointer notes, including untracked files and changed note types."""
    def git(*args: str) -> bytes:
        return subprocess.check_output(["git", "-C", str(root), *args], stderr=subprocess.PIPE)

    if Path(os.fsdecode(git("rev-parse", "--show-toplevel")).strip()).resolve() != root:
        raise ValueError("the vault must be the Git repository root")
    base = os.fsdecode(git("rev-parse", "--verify", "--end-of-options", f"{base_ref}^{{commit}}")).strip()
    changed = git("diff", "--no-renames", "--name-only", "--diff-filter=AM", "-z", base, "--", "*.md")
    untracked = git("ls-files", "--others", "--exclude-standard", "-z", "--", "*.md")
    untracked_paths = {os.fsdecode(p) for p in untracked.split(b"\0") if p}
    paths = {os.fsdecode(p) for p in changed.split(b"\0") if p} | untracked_paths
    result = []
    for name in sorted(paths):
        path = root / name
        if not path.is_file() or path.is_symlink() or Path(name).parts[0] in SKIP_DIRS:
            continue
        fields, _ = frontmatter(path.read_text(encoding="utf-8", errors="replace"))
        kind = fields.get("type", "").casefold()
        if kind not in {"directory-file", "directory-location"}:
            continue
        previous = ""
        if name not in untracked_paths:
            try:
                previous = git("show", f"{base}:{name}").decode("utf-8", errors="replace")
            except subprocess.CalledProcessError:
                pass
        old_fields, _ = frontmatter(previous)
        if old_fields.get("type", "").casefold() != kind:
            result.append(path)
    return result


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("vault", nargs="?", default=".", help="Cerebrum vault directory")
    parser.add_argument("--check-new-pointers", action="store_true", help="review new Drive pointer notes against Git")
    parser.add_argument("--base-ref", default="HEAD", help="Git commit or ref for the pointer check")
    parser.add_argument("--allow-pointer", action="append", default=[], metavar="PATH", help="explicitly reviewed vault-relative pointer path")
    args = parser.parse_args()
    root = Path(args.vault).expanduser().resolve()
    if root.name.casefold() != "cerebrum" or not root.is_dir():
        parser.error("pass the live Cerebrum directory itself; archive and parent folders are not accepted")

    files = markdown_files(root)
    by_stem: dict[str, list[Path]] = {}
    for path in files:
        by_stem.setdefault(path.stem.casefold(), []).append(path)

    errors: list[str] = []
    def report(path: Path, message: str, line: int | None = None) -> None:
        relative = path.relative_to(root).as_posix()
        errors.append(f"{relative}:{line}: {message}" if line else f"{relative}: {message}")
    if args.check_new_pointers:
        try:
            pointers = new_pointer_notes(root, args.base_ref)
        except (OSError, ValueError, subprocess.CalledProcessError) as error:
            parser.error(f"cannot compare pointer notes with Git: {error}")
        allowed = set(args.allow_pointer)
        for path in pointers:
            if path.relative_to(root).as_posix() not in allowed:
                report(path, "new pointer needs review; link the Drive folder or source directly, or explicitly allow this path")

    for path in files:
        text = path.read_text(encoding="utf-8", errors="replace")
        fields, body = frontmatter(text)
        relative = path.relative_to(root)
        record_type = fields.get("type", "").casefold()
        canonical_location = (bool(fields) and len(relative.parts) >= 3
                              and relative.parts[0].casefold() in {"projects", "areas"}
                              and path.stem == path.parent.name and record_type != "index")
        if canonical_location or record_type in {"project", "area"}:
            if path.stem != path.parent.name:
                report(path, "canonical record filename must match its folder")
            if record_type not in {"project", "area"}:
                report(path, "canonical record needs type: project or area")
                continue
            if fields.get("status", "").casefold() not in STATUSES:
                report(path, "status must be active, paused, completed, or archived")
            if fields.get("priority", "").casefold() not in PRIORITIES:
                report(path, "priority must be critical, high, medium, or low")
            status = fields.get("status", "").casefold()
            if record_type == "project" and status == "active" and not nonempty(fields, "next_action"):
                report(path, "active project needs a next_action")
            if record_type == "area" and status in {"active", "paused"} and not nonempty(fields, "review_date"):
                report(path, f"{status} area needs a review_date")

        body = FENCED.sub("", body)
        for pattern, resolver in ((WIKILINK, resolve_wikilink), (MARKDOWN_LINK, resolve_markdown_link)):
            for match in pattern.finditer(body):
                target = match.group(1).strip()
                if pattern is MARKDOWN_LINK:
                    if target.startswith("<") and ">" in target:
                        target = target[1:target.index(">")]
                    else:
                        target = target.split(maxsplit=1)[0]
                resolved = (resolver(target, path, root, by_stem) if pattern is WIKILINK
                            else resolver(target, path, root))
                if not resolved:
                    line = body.count("\n", 0, match.start()) + 1
                    report(path, f"unresolved local link: {target}", line)

    bases = base_files(root)
    for path in bases:
        content = path.read_text(encoding="utf-8", errors="replace").casefold()
        if "file.basename.lower()" not in content or '"readme"' not in content:
            report(path, "Base must explicitly exclude README files case-insensitively")

    if errors:
        for issue in errors[:100]:
            print(issue)
        if len(errors) > 100:
            print(f"... {len(errors) - 100} additional issues")
        print(f"\nCerebrum check failed: {len(errors)} issue(s) across {len(files)} Markdown files and {len(bases)} Bases.")
        return 1
    print(f"Cerebrum check passed: {len(files)} Markdown files and {len(bases)} Bases checked.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
