"""Validate workflow paths and, optionally, migration source parity."""
import argparse
import hashlib
import json
from pathlib import Path

from route import load_manifest, resolve_root

BASE = Path(__file__).resolve().parent


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sources", action="store_true", help="Check original files before migration")
    args = parser.parse_args()
    manifest = load_manifest(BASE)
    errors = []
    shared = json.loads((BASE / "shared-skills.json").read_text())
    for skill in shared:
        if args.sources and not Path(skill["path"]).expanduser().is_file():
            errors.append("Missing shared skill: " + skill["name"])
        for workflow in skill["workflows"]:
            if not (BASE / "guides" / (workflow + ".md")).is_file():
                errors.append("Missing shared workflow: " + workflow)
    preview = BASE / "removal-preview.json"
    items = json.loads(preview.read_text()) if preview.exists() else []
    removed = {item["path"] for item in items if item.get("status") == "removed"}
    entrypoints = {resolve_root(p["root"], BASE) / "AGENTS.md" for p in manifest["projects"] if p.get("entrypoint")}
    for path in entrypoints:
        if not path.is_file() or "<!-- athena-workflow-entry -->" not in path.read_text() or "route.py" not in path.read_text():
            errors.append("Missing or invalid Athena entry point: " + str(path))
    for project in manifest["projects"]:
        for kind, path in project.get("knowledge", {}).items():
            if not Path(path).expanduser().is_file():
                errors.append("Missing project knowledge " + kind + ": " + path)
        if not resolve_root(project["root"], BASE).is_dir():
            errors.append("Missing project: " + project["root"])
        for guide in project["guides"]:
            path = BASE / guide["path"]
            if not path.resolve().is_file():
                errors.append("Missing guide: " + str(path))
            source = Path(guide["source"]).expanduser()
            if not source.is_absolute():
                source = resolve_root(".", BASE) / source
            if project.get("guidance_mode") == "local" and not source.is_file():
                errors.append("Missing local guide: " + str(source))
            elif args.sources and guide["source"] not in removed and project.get("guidance_mode") != "local":
                if not source.is_file() or sha(path.resolve()) != sha(source):
                    errors.append("Changed or missing guide: " + guide["source"])
        for skill in project["skills"]:
            path = BASE / skill["path"] / "SKILL.md"
            if not path.resolve().is_file():
                errors.append("Missing skill: " + str(path))
            if project.get("guidance_mode") == "local" or skill.get("local"):
                if not Path(skill["source"]).expanduser().is_file():
                    errors.append("Missing local skill: " + skill["source"])
    for item in items:
        if item.get("status") == "excluded" or not item["preserved"]:
            continue
        source = Path(item["path"]).expanduser()
        dest = Path(item["preserved"]).expanduser() if item["preserved"].startswith("~/") else BASE / item["preserved"]
        if not dest.is_file():
            errors.append("Missing preserved file: " + str(dest))
        elif args.sources and item.get("status") in ("removed", "proposed"):
            if sha(dest) != item["sha256"] or (source.exists() and source not in entrypoints and sha(source) != item["sha256"]):
                errors.append("Changed migration copy: " + item["path"])
    if errors:
        print("\n".join(errors))
        raise SystemExit(1)
    print("Validated", len(manifest["projects"]), "project roots and migration paths")


if __name__ == "__main__":
    main()
