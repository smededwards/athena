"""Read Athena's project agent settings."""

import tomllib
from pathlib import Path


def project_settings(config_path, name, model_override=None):
    with config_path.open("rb") as source:
        config = tomllib.load(source)
    defaults = config.get("defaults", {})
    projects = config.get("projects", {})
    if not isinstance(defaults, dict) or not isinstance(projects, dict):
        raise ValueError("defaults and projects must be TOML tables.")
    if name not in projects:
        raise ValueError(f"Unknown project {name!r}. Add it to {config_path}.")
    project = projects[name]
    if not isinstance(project, dict):
        raise ValueError(f"Project {name!r} must be a TOML table.")
    settings = defaults | project
    if model_override is not None:
        settings["model"] = model_override
    for key in ("agent", "model", "directory"):
        if not isinstance(settings.get(key), str) or not settings[key].strip():
            raise ValueError(f"Project {name!r} needs a non-empty {key} string.")
    if settings["agent"] != "codex":
        raise ValueError("Only the codex agent is supported.")
    if settings["model"].startswith("-") or any(c.isspace() for c in settings["model"]):
        raise ValueError("Model must be a model ID without whitespace or a leading '-'.")
    directory = Path(settings["directory"]).expanduser()
    if not directory.is_absolute():
        directory = config_path.parent / directory
    directory = directory.resolve()
    if not directory.is_dir():
        raise ValueError(f"Project directory does not exist: {directory}")
    return directory, settings["model"]
