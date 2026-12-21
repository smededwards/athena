# Local Cerebrum MVP

## Scope

The MVP is a small Athena-owned MCP server implemented in `.agents/scripts/athena_mcp.py` with Python's standard library. It uses stdio, reads the live Cerebrum vault, and has no write or sync tools. The initial tools list canonical active/paused Projects and Areas, read one canonical record or Drive-Folders resource note, search those records and resource notes by keywords, and summarize current attention.

The project-level Codex configuration is in [`.codex/config.toml`](../../.codex/config.toml). The launcher is [`.agents/scripts/start-athena-mcp.sh`](../../.agents/scripts/start-athena-mcp.sh). It uses `/Users/smededwards/Obsidian/Cerebrum` by default; set `CEREBRUM_VAULT` to override that path.

## Start

From the Athena repository, start a new Codex session after trusting the repository so Codex loads the project MCP configuration. To start the MCP process directly for diagnosis, run:

```sh
.agents/scripts/start-athena-mcp.sh
```

The server speaks MCP over stdio, so a direct invocation waits for a client connection. Stop it with Ctrl-C. The registered `cerebrum` server provides `get_current_attention`, `list_records`, `read_note`, and `search_notes`.

## Terminal CLI

The project command is implemented in [`bin/cerebrum`](../../bin/cerebrum). It provides `cerebrum attention`, `cerebrum list [all|project|area]`, `cerebrum read <vault-relative-path>`, and `cerebrum search <words>`. These commands call the same Athena-owned functions as the MCP server.

`cerebrum update record <folder-name> --set FIELD=VALUE` writes approved scalar metadata to one canonical Project or Area note. Record names match their folder names case-insensitively, so `cerebrum update record perseus --set status=paused` resolves the `Perseus` Area. A vault-relative canonical path is also accepted. Repeat `--set` for multiple fields. Supported fields are `status`, `priority`, `intention`, `next_action`, `due_date`, and `review_date`; `last_updated` is set automatically. `--dry-run` validates and previews the update without saving. It cannot change resource notes or arbitrary Markdown.

Example: `cerebrum update record Corvus --set status=active --set 'next_action=Review the current queue'`.

`cerebrum update corvus` starts an interactive Codex session in Athena, grants that session write access to the live Cerebrum folder, and requests the installed Corvus skill. Codex's normal approval flow remains active; the workflow asks before external Google Workspace changes. The executable can be linked into a directory on `PATH` for use from any working directory.

## Validate The Vault

Run these scripts from Athena:

```sh
python3 .agents/scripts/check-cerebrum.py /Users/smededwards/Obsidian/Cerebrum
python3 .agents/scripts/check-cerebrum-links.py /Users/smededwards/Obsidian/Cerebrum
```

The first validates canonical record metadata and local links. The second checks Markdown and Obsidian links. Both reject an archive or parent directory as the vault root. The checks adapt the archived Cerebrum-Arc `check-cerebrum.py` and `check-links.py` scripts to the live vault path conventions.

## Safety And Source

The server adapts the separation of vault access, tool registration, and read-only scope used by [Markdown Vault MCP](https://github.com/pvliesdonk/markdown-vault-mcp), whose project declares an MIT license. Athena's server code is a small independent implementation and does not copy the reference server. The skills adapt internal workflows from archived Cerebrum-Arc. The server itself exposes no write or Git-sync capability. Its path checks reject paths outside the live vault and symlink traversal. It excludes the archive and noncanonical Project/Area notes, including Absentia/Absent Light.

This is a developer-machine MVP, not a hosted service. Reads and keyword searches walk the small allowed record set on demand; there is no persistent index, semantic search, or Git sync. Sync remains behind a future Lucian runner.

## Cerebrum-Arc Archive Review

The `.agents.zip` archive includes capture, Project/Area, reviews, archive, writing and planning skills, plus link, heading, plain-text and vault validators. Athena now includes these skills adapted to current Cerebrum paths and fields. Record edits, archive moves, and external actions still require explicit user direction; the MCP server does not expose write tools. The validator suite checks metadata and links, then applies the archived heading and punctuation conventions with current Cerebrum's em dash and middle dot allowed.

The `.codex.zip` archive contains hooks that inject and check planning-with-files context at session, prompt, tool, compaction, permission, and stop events. Athena includes the adapted hooks in `.codex/hooks.json`, bound to Athena's `.planning/` directory. Codex requires project hooks to be reviewed and trusted before running them. [Current Codex hooks guidance](https://learn.chatgpt.com/docs/hooks)
