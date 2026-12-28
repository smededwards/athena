"""Select Athena workflows and project guidance without executing project commands."""
import argparse
import json
import re
from pathlib import Path

BASE = Path(__file__).resolve().parent
PATTERNS = {
    "development": r"\b(code|coding|develop|development|programming|bug|refactor|lint|pr|pull request|laravel|wordpress|api|software|unit tests|integration tests)\b",
    "writing": r"\b(write|writing|poem|poetry|poetry|prose|draft|edit|grammar|copywriting|article|rewrite)\b",
    "design": r"\b(design|ui|ux|interface|screen|layout|visual|accessibility|figma|frontend|front-end)\b",
    "research": r"\b(research|investigate|compare|sources|literature)\b",
    "security": r"\b(security|vulnerability|vulnerabilities|audit|owasp|threat)\b",
    "vault": r"\b(vault|obsidian|cerebrum|wikilink|frontmatter)\b",
    "conversion": r"\b(markitdown|document conversion|convert (?:a |the |this |these |local )?(?:files?|documents?|pdfs?|docx|pptx|xlsx|epubs?)|(?:pdf|docx|pptx|xlsx) to markdown)\b",
    "career": r"\b(job search|job application|job posting|job listing|job interview|career ops|CV|resume)\b",
    "planning": r"\b(implementation plan|project plan|plan (?:a|an|the|this|our|my|for)|roadmap|planning)\b",
    "learning": r"\b(session learning|improve (?:the )?(?:skill|workflow|system)|review assistant sessions)\b",
    "release": r"\b(release|deploy|deployment|publish|publishing|changelog)\b",
}
ALIASES = {
    "poetry-title-craft": "poem poetry title titles",
    "poetry-revision-check": "poem poetry draft revision review",
    "poetry-home-repair": "poem poetry idea imagery craft",
    "faber-ready": "poem poetry submission shortlist",
    "grammar-check": "grammar prose spelling punctuation",
    "laravel-best-practices": "laravel php",
    "tailwindcss-development": "tailwind css styling design",
    "testing-best-practices": "test tests testing",
}
STOP = {"workflow", "workflows", "project", "system", "check", "best", "practices", "a", "an", "in", "on", "to", "of", "is", "the", "and", "for", "with", "from", "this", "that", "use", "when", "code", "skill", "skills"}


def load_manifest(base):
    local = base / "projects.local.json"
    return json.loads((local if local.exists() else base / "projects.json").read_text())


def resolve_root(value, base):
    path = Path(value).expanduser()
    return (path if path.is_absolute() else base.parents[1] / path).resolve()


def words(text):
    return set(re.findall(r"[a-z0-9]+", text.lower())) - STOP


def route(cwd, task, base=BASE):
    cwd = Path(cwd).expanduser().resolve()
    manifest = load_manifest(base)
    matched = []
    for project in manifest["projects"]:
        root = resolve_root(project["root"], base)
        if cwd.is_relative_to(root):
            matched.append((len(root.parts), root, project))
    matched.sort(key=lambda item: item[0])
    workflows = [name for name, pattern in PATTERNS.items() if re.search(pattern, task, re.I)]
    if "development" not in workflows and not set(workflows) & {"writing", "design", "vault", "career"} and re.search(r"\b(implement|fix|test|tests|build|feature)\b", task, re.I):
        workflows.append("development")
    if "development" not in workflows and "design" in workflows and re.search(r"\b(implement|build)\b", task, re.I):
        workflows.append("development")
    if "development" in workflows and re.search(r"\b(page|screen|interface)\b", task, re.I) and "design" not in workflows:
        workflows.append("design")
    if re.search(r"\b(?:pr|pull request)\b", task, re.I):
        workflows.append("pull-requests")
    workflows.insert(0, "general")
    guides, skills = [], {}
    for _, root, project in matched:
        if not project.get("active", False):
            continue
        for guide in project["guides"]:
            scope = root / guide.get("scope", ".")
            if cwd.is_relative_to(scope):
                path = Path(guide["source"]).expanduser() if project.get("guidance_mode") == "local" else base / guide["path"]
                guides.append({"source": guide["source"], "path": str(path), "kind": guide["kind"]})
        for skill in project["skills"]:
            scope = root / skill.get("scope", ".")
            if cwd.is_relative_to(scope):
                local = project.get("guidance_mode") == "local" or skill.get("local")
                if local:
                    source = Path(skill["source"]).expanduser()
                    if any(part in source.parts for part in (".cursor", ".claude")):
                        continue
                    skill = skill | {"path": str(source.parent)}
                skills[skill["path"]] = (skill, len(root.parts))
    stacks = sorted({stack for _, _, p in matched if p.get("active", False) for stack in p.get("stacks", [])})
    query = words(task + " " + " ".join(stacks) if "development" in workflows else task)
    # Project-specific skills take precedence over shared skills with the same name.
    shared_file = base / "shared-skills.json"
    shared = json.loads(shared_file.read_text()) if shared_file.exists() else []
    project_names = {skill["name"] for skill, _ in skills.values()}
    required = []
    shared_scores = {}
    for skill in shared:
        if not set(skill["workflows"]) & set(workflows):
            continue
        path = str(Path(skill["path"]).expanduser().parent)
        if set(skill.get("required_for", [])) & set(workflows):
            required.append({"name": skill["name"], "path": str(Path(path) / "SKILL.md")})
        if skill["name"] in project_names:
            continue
        matches = sum(bool(re.search(r"(?<!\w)" + re.escape(t) + r"(?!\w)", task, re.I)) for t in skill["triggers"])
        skills[path] = ({"name": skill["name"]}, -1)
        shared_scores[path] = 4 + matches if matches else 0
    ranked = []
    for path, (skill, depth) in skills.items():
        name_words = words(skill["name"].replace("-", " "))
        score = 3 * len(query & name_words) + len(query & words(skill.get("description", ""))) + 2 * len(query & words(ALIASES.get(skill["name"], "")))
        score = shared_scores.get(path, score)
        if score >= 4 and skill["name"] not in {r["name"] for r in required}:
            ranked.append((score, depth, skill["name"], path))
    ranked.sort(key=lambda row: (-row[0], -row[1], row[2]))
    available = {}
    for path, (skill, depth) in sorted(skills.items(), key=lambda item: item[1][1]):
        available[skill["name"]] = path
    selected = {}
    for _, _, name, path in ranked:
        selected.setdefault(name, path)
    owner = next((p for _, _, p in reversed(matched) if p.get("active") and p.get("knowledge")), None)
    project_knowledge = {key: str(Path(path).expanduser()) for key, path in owner["knowledge"].items()} if owner else None
    if project_knowledge:
        project_knowledge["kind"] = owner.get("knowledge_kind", "project")
    return {
        "project_knowledge": project_knowledge,
        "workflows": [{"name": name, "path": str(base / "guides" / (name + ".md"))} for name in dict.fromkeys(workflows)],
        "stacks": stacks,
        "projects": [p["root"] for _, _, p in matched if p.get("active", False)],
        "pending_projects": [p["root"] for _, _, p in matched if not p.get("active", False)],
        "project_guidance": [g for g in guides if g["kind"] == "guide"],
        "project_references": [g for g in guides if g["kind"] != "guide"],
        "required_skills": required,
        "available_skills": [{"name": name, "path": str(base / path / "SKILL.md")} for name, path in sorted(available.items())],
        "candidate_skills": [{"name": name, "path": str(base / path / "SKILL.md")} for name, path in list(selected.items())[:5]],
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cwd", default=".")
    parser.add_argument("--task", required=True, help="Short task summary; no private data")
    args = parser.parse_args()
    print(json.dumps(route(args.cwd, args.task), indent=2))


if __name__ == "__main__":
    main()
