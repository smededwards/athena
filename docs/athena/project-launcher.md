# Project Agent Launcher

Athena selects a project's model before starting a one-shot Codex task. This first version requires Python 3.11+ and an authenticated Codex CLI on `PATH`.

## Configure Projects

Edit [`projects.toml`](../../projects.toml) in Athena. The `athena` entry points to this checkout and pins `gpt-6-luna`, copied from the local Codex setting at implementation time. This is a configured preference, not a guarantee of account access to that model.

```toml
[defaults]
agent = "codex"
model = "gpt-6-luna"

[projects.athena]
directory = "."
model = "gpt-6-luna"
```

Add another `[projects.<name>]` table with its directory and optional model override. Relative directories resolve from `projects.toml`, regardless of the terminal's current directory. Absolute paths and `~` are supported. Model selection uses the command's `--model` override, then the project's model, then the default model. Only `codex` is supported as the agent.

## Run A Task

From the Athena checkout:

```bash
./bin/athena run athena "Review the current changes" --dry-run
./bin/athena run athena "Review the current changes"
./bin/athena run athena "Review the current changes" --model YOUR_MODEL_ID
```

To use `athena` from any directory, add Athena's `bin` directory to your shell's `PATH`:

```bash
export PATH="$HOME/Developer/athena/bin:$PATH"
athena run athena "Review the current changes" --dry-run
```

The launcher prints the project, directory, agent and selected model. Dry runs validate configuration without starting Codex. Real runs pass the task through standard input and use Codex's `workspace-write` sandbox with `on-request` approvals. Existing Codex authentication and configuration still apply. The configured project directory becomes the working root; its agent instructions apply.

An invalid configuration or missing CLI produces an error. Codex reports model access and execution failures; Athena returns the failure without retrying with a different model. Changing this configuration affects subsequent Athena launches, not running sessions or independently opened desktop sessions. `cerebrum update record <name>` and `cerebrum update corvus` also select the Cerebrum model from this config; `cerebrum update record <name> --set` edits metadata directly without an agent. Artemis retains its existing launch behaviour.

## Verify

```bash
python3 -m unittest discover -s tests
```

The checks cover model precedence, relative paths, invalid configuration, dry runs, missing Codex, literal task forwarding and failure propagation. They mock Codex and make no paid model calls.
