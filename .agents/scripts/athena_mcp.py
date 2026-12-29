#!/usr/bin/env python3
"""Small read-only Athena MCP server for canonical Cerebrum work records."""

from __future__ import annotations

import json
import os
import re
import sys
import tempfile
from datetime import date, timedelta
from pathlib import Path, PurePosixPath
from typing import Any

STATUSES = {"active", "paused", "completed", "archived"}
PRIORITIES = {"critical": 0, "high": 1, "medium": 2, "low": 3}
ALLOWED_ROOTS = {"Projects", "Areas", "Resources/Drive-Folders"}
FRONTMATTER = re.compile(r"\A---\s*\n(.*?)\n---\s*(?:\n|\Z)", re.S)


class RequestError(ValueError):
    pass


def vault_root() -> Path:
    root = Path(os.environ.get("CEREBRUM_VAULT") or str(Path.home() / "Obsidian" / "Cerebrum")).expanduser()
    if root.name.casefold() != "cerebrum" or not root.is_dir():
        raise RequestError("Configured path must be the live Cerebrum vault directory.")
    return root.resolve()


def parse_frontmatter(text: str) -> dict[str, str]:
    match = FRONTMATTER.match(text)
    if not match:
        return {}
    fields: dict[str, str] = {}
    for line in match.group(1).splitlines():
        item = re.match(r"^([A-Za-z_][\w-]*):\s*(.*?)\s*$", line)
        if item:
            fields[item.group(1)] = item.group(2).strip().strip("'\"")
    return fields


def safe_note(relative: str) -> tuple[Path, str]:
    root = vault_root()
    rel = PurePosixPath(relative)
    if rel.is_absolute() or not rel.parts or any(part in {".", ".."} for part in rel.parts):
        raise RequestError("Use a vault-relative note path.")
    rel_text = rel.as_posix()
    if not any(rel_text.startswith(prefix + "/") for prefix in ALLOWED_ROOTS) or rel.suffix.casefold() != ".md":
        raise RequestError("Only canonical Project/Area notes and Drive-Folders resource notes are available.")
    path = root.joinpath(*rel.parts)
    cursor = root
    for part in rel.parts:
        cursor = cursor / part
        if cursor.is_symlink():
            raise RequestError("Symlink paths are not available through Athena.")
    resolved = path.resolve()
    if not resolved.is_relative_to(root) or not resolved.is_file():
        raise RequestError("Note does not exist inside the live Cerebrum vault.")
    if rel.parts[0] in {"Projects", "Areas"}:
        fields = parse_frontmatter(resolved.read_text(encoding="utf-8", errors="replace"))
        expected_type = rel.parts[0][:-1].casefold()
        if resolved.stem != resolved.parent.name or fields.get("type", "").casefold() != expected_type:
            raise RequestError("Only canonical Project and Area records are available.")
    return resolved, rel_text


def record_files(record_type: str = "all") -> list[tuple[Path, str, dict[str, str]]]:
    if record_type not in {"all", "project", "area"}:
        raise RequestError("record_type must be all, project, or area.")
    root = vault_root()
    result = []
    folders = [record_type.title() + "s"] if record_type != "all" else ["Projects", "Areas"]
    for folder in folders:
        base = root / folder
        if not base.is_dir():
            continue
        for path in sorted(base.rglob("*.md")):
            rel = path.relative_to(root).as_posix()
            if path.is_symlink() or path.stem != path.parent.name:
                continue
            try:
                resolved, rel = safe_note(rel)
            except RequestError:
                continue
            text = resolved.read_text(encoding="utf-8", errors="replace")
            result.append((resolved, rel, parse_frontmatter(text)))
    return result


def date_field(value: str) -> date | None:
    try:
        return date.fromisoformat(value)
    except (TypeError, ValueError):
        return None


def record_summary(path: Path, relative: str, fields: dict[str, str]) -> dict[str, str]:
    return {"path": relative, "title": fields.get("title") or path.stem,
            "type": fields.get("type", "").casefold(), "status": fields.get("status", "").casefold(),
            "priority": fields.get("priority", "").casefold(), "next_action": fields.get("next_action", ""),
            "due_date": fields.get("due_date", ""), "review_date": fields.get("review_date", "")}


def list_records(args: dict[str, Any]) -> dict[str, Any]:
    kind = args.get("record_type", "all")
    status_filter = args.get("status", ["active", "paused"])
    if isinstance(status_filter, str):
        status_filter = [status_filter]
    if not isinstance(status_filter, list) or any(s not in STATUSES for s in status_filter):
        raise RequestError("status must be a list of supported statuses.")
    limit = min(max(int(args.get("limit", 100)), 1), 200)
    records = [record_summary(path, relative, fields) for path, relative, fields in record_files(kind)
               if fields.get("status", "").casefold() in status_filter]
    return {"records": records[:limit], "count": len(records), "truncated": len(records) > limit}


def read_note(args: dict[str, Any]) -> dict[str, Any]:
    path, relative = safe_note(str(args.get("path", "")))
    text = path.read_text(encoding="utf-8", errors="replace")
    return {"path": relative, "content": text, "frontmatter": parse_frontmatter(text)}


def update_record(relative: str, changes: dict[str, str], *, dry_run: bool = False) -> dict[str, Any]:
    """Update approved scalar metadata on one canonical Project or Area note."""
    path, rel = safe_note(relative)
    if not rel.startswith(("Projects/", "Areas/")):
        raise RequestError("Only canonical Project and Area metadata can be updated directly.")
    if not changes:
        raise RequestError("Provide at least one --set field=value change.")
    allowed = {"status", "priority", "intention", "next_action", "due_date", "review_date"}
    unknown = sorted(set(changes) - allowed)
    if unknown:
        raise RequestError(f"Unsupported field(s): {', '.join(unknown)}")

    rendered: dict[str, str] = {}
    for field, value in changes.items():
        if "\n" in value or "\r" in value:
            raise RequestError(f"{field} must be a single-line value.")
        cleaned = value.strip()
        if field == "status":
            if cleaned.casefold() not in STATUSES:
                raise RequestError(f"status must be one of: {', '.join(sorted(STATUSES))}.")
            rendered[field] = cleaned.casefold()
        elif field == "priority":
            if cleaned.casefold() not in PRIORITIES:
                raise RequestError(f"priority must be one of: {', '.join(PRIORITIES)}.")
            rendered[field] = cleaned.casefold()
        elif field in {"due_date", "review_date"}:
            if cleaned.casefold() in {"", "null", "~"}:
                rendered[field] = "null"
            elif date_field(cleaned) is None:
                raise RequestError(f"{field} must be YYYY-MM-DD or null.")
            else:
                rendered[field] = json.dumps(cleaned, ensure_ascii=False)
        else:
            rendered[field] = json.dumps(cleaned, ensure_ascii=False)

    original = path.read_text(encoding="utf-8")
    match = FRONTMATTER.match(original)
    if match is None:
        raise RequestError("Canonical record has no supported YAML frontmatter.")
    fields = parse_frontmatter(original)
    if "last_updated" not in fields:
        raise RequestError("Canonical record is missing last_updated; review it before updating.")
    rendered["last_updated"] = json.dumps(date.today().isoformat())

    lines = match.group(1).splitlines()
    seen: set[str] = set()
    updated_lines = []
    for line in lines:
        item = re.match(r"^([A-Za-z_][\w-]*):\s*(.*?)\s*$", line)
        if item and item.group(1) in rendered:
            key = item.group(1)
            updated_lines.append(f"{key}: {rendered[key]}")
            seen.add(key)
        else:
            updated_lines.append(line)
    for key, value in rendered.items():
        if key not in seen:
            updated_lines.append(f"{key}: {value}")
    new_text = original[:match.start(1)] + "\n".join(updated_lines) + original[match.end(1):]

    if not dry_run:
        mode = path.stat().st_mode
        temp_name = None
        try:
            with tempfile.NamedTemporaryFile("w", encoding="utf-8", dir=path.parent,
                                             prefix=".cerebrum-update-", delete=False) as temp:
                temp_name = temp.name
                temp.write(new_text)
                temp.flush()
                os.fsync(temp.fileno())
            os.chmod(temp_name, mode)
            os.replace(temp_name, path)
        finally:
            if temp_name and os.path.exists(temp_name):
                os.unlink(temp_name)
    return {"path": rel, "updated_fields": sorted(changes),
            "last_updated": date.today().isoformat(), "dry_run": dry_run}


def search_notes(args: dict[str, Any]) -> dict[str, Any]:
    query = str(args.get("query", "")).strip().casefold()
    if not query:
        raise RequestError("query must not be empty.")
    limit = min(max(int(args.get("limit", 10)), 1), 50)
    terms = [term for term in re.split(r"\s+", query) if term]
    hits = []
    for path, relative, fields in record_files("all"):
        text = path.read_text(encoding="utf-8", errors="replace")
        if all(term in text.casefold() for term in terms):
            hits.append({"path": relative, "title": fields.get("title", path.stem),
                         "status": fields.get("status", ""), "snippet": text[:500]})
    root = vault_root() / "Resources" / "Drive-Folders"
    if root.is_dir():
        for path in sorted(root.glob("*.md")):
            try:
                path, relative = safe_note(path.relative_to(vault_root()).as_posix())
            except RequestError:
                continue
            text = path.read_text(encoding="utf-8", errors="replace")
            if all(term in text.casefold() for term in terms):
                hits.append({"path": relative,
                             "title": parse_frontmatter(text).get("title", path.stem),
                             "status": "", "snippet": text[:500]})
    return {"results": hits[:limit], "count": len(hits), "truncated": len(hits) > limit}


def current_attention(args: dict[str, Any]) -> dict[str, Any]:
    anchor_text = str(args.get("anchor_date", date.today().isoformat()))
    anchor = date_field(anchor_text)
    if anchor is None:
        raise RequestError("anchor_date must use YYYY-MM-DD.")
    canonical = [record_summary(path, rel, fields) for path, rel, fields in record_files("all")]
    records = [item for item in canonical if item["status"] in {"active", "paused"}]
    lanes: dict[str, list[dict[str, str]]] = {"due_or_overdue": [], "next_actions": [], "reviews_due": [],
                                              "paused_returning": [], "needs_metadata": []}
    warnings: list[dict[str, str]] = []
    for record in records:
        due, review = date_field(record["due_date"]), date_field(record["review_date"])
        if record["status"] == "active" and due and due <= anchor + timedelta(days=7):
            lanes["due_or_overdue"].append(record)
        if record["status"] == "active" and record["type"] == "project" and record["next_action"].strip():
            lanes["next_actions"].append(record)
        if record["status"] == "active" and record["type"] == "area" and review and review <= anchor:
            lanes["reviews_due"].append(record)
        if record["status"] == "paused" and review and review <= anchor:
            lanes["paused_returning"].append(record)
        missing = (record["priority"] not in PRIORITIES or
                   (record["status"] == "active" and record["type"] == "project" and not record["next_action"].strip()) or
                   (record["status"] in {"active", "paused"} and record["type"] == "area" and review is None))
        if missing:
            lanes["needs_metadata"].append(record)
        for field_name, raw, parsed in (("due_date", record["due_date"], due),
                                         ("review_date", record["review_date"], review)):
            if raw.strip() and parsed is None:
                warnings.append({"path": record["path"], "field": field_name,
                                 "message": "Expected a valid YYYY-MM-DD date."})
    for items in lanes.values():
        items.sort(key=lambda item: (PRIORITIES.get(item["priority"], 99),
                                     date_field(item["due_date"]) or date.max, item["title"].casefold()))
    return {"anchor_date": anchor.isoformat(),
            "lanes": {name: {"count": len(items), "items": items[:3]} for name, items in lanes.items()},
            "unique_records": len(records), "warnings": warnings}


TOOLS = [
    {"name": "get_current_attention", "description": "Summarize active and paused canonical Projects and Areas by explicit attention metadata.",
     "inputSchema": {"type": "object", "properties": {"anchor_date": {"type": "string"}}}},
    {"name": "list_records", "description": "List canonical active or paused Project and Area records.",
     "inputSchema": {"type": "object", "properties": {"record_type": {"type": "string", "enum": ["all", "project", "area"]},
                     "status": {"type": "array", "items": {"type": "string", "enum": sorted(STATUSES)}}, "limit": {"type": "integer"}}}},
    {"name": "read_note", "description": "Read one canonical Project or Area note or one Drive-Folders resource note.",
     "inputSchema": {"type": "object", "properties": {"path": {"type": "string"}}, "required": ["path"]}},
    {"name": "search_notes", "description": "Search canonical Project and Area records and Drive-Folders resource notes by keywords.",
     "inputSchema": {"type": "object", "properties": {"query": {"type": "string"}, "limit": {"type": "integer"}}, "required": ["query"]}},
]


def call_tool(name: str, args: dict[str, Any]) -> dict[str, Any]:
    actions = {"get_current_attention": current_attention, "list_records": list_records,
               "read_note": read_note, "search_notes": search_notes}
    if name not in actions:
        raise RequestError(f"Unknown tool: {name}")
    return actions[name](args)


def response(request_id: Any, result: dict[str, Any] | None = None,
             error: dict[str, Any] | None = None) -> dict[str, Any]:
    value: dict[str, Any] = {"jsonrpc": "2.0", "id": request_id}
    value["error" if error else "result"] = error or result
    return value


def handle(message: dict[str, Any]) -> dict[str, Any] | None:
    method, request_id = message.get("method"), message.get("id")
    params = message.get("params") or {}
    if method in {"notifications/initialized", "notifications/cancelled"}:
        return None
    if method == "initialize":
        return response(request_id, {"protocolVersion": params.get("protocolVersion", "2024-11-05"),
                                    "capabilities": {"tools": {"listChanged": False}},
                                    "serverInfo": {"name": "athena-cerebrum", "version": "0.1.0"},
                                    "instructions": "Read-only access to canonical Cerebrum Project and Area records and Drive resource notes."})
    if method == "ping":
        return response(request_id, {})
    if method == "tools/list":
        return response(request_id, {"tools": TOOLS})
    if method == "tools/call":
        try:
            value = call_tool(str(params.get("name", "")), params.get("arguments") or {})
            return response(request_id, {"content": [{"type": "text", "text": json.dumps(value, ensure_ascii=False)}],
                                        "structuredContent": value, "isError": False})
        except (RequestError, OSError, ValueError, TypeError) as exc:
            return response(request_id, {"content": [{"type": "text", "text": str(exc)}], "isError": True})
    if request_id is None:
        return None
    return response(request_id, error={"code": -32601, "message": f"Method not found: {method}"})


def main() -> None:
    for line in sys.stdin:
        try:
            message = json.loads(line)
            if not isinstance(message, dict):
                continue
            result = handle(message)
            if result is not None:
                sys.stdout.write(json.dumps(result, ensure_ascii=False, separators=(",", ":")) + "\n")
                sys.stdout.flush()
        except json.JSONDecodeError as exc:
            sys.stderr.write(f"Ignored invalid JSON-RPC line: {exc}\n")


if __name__ == "__main__":
    main()
