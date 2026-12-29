# Local Cerebrum MVP

## Scope

The MVP is a small Athena-owned MCP server implemented in `.agents/scripts/athena_mcp.py` with Python's standard library. It uses stdio, reads the live Cerebrum vault, and has no write or sync tools. The initial tools list canonical active/paused Projects and Areas, read one canonical record or Drive-Folders resource note, search those records and resource notes by keywords, and summarize current attention.

The project-level Codex configuration is in [`.codex/config.toml`](../../.codex/config.toml). The launcher is [`.agents/scripts/start-athena-mcp.sh`](../../.agents/scripts/start-athena-mcp.sh). It uses `~/Obsidian/Cerebrum` by default; set `CEREBRUM_VAULT` to override that path.

## Start

From the Athena repository, start a new Codex session after trusting the repository so Codex loads the project MCP configuration. To start the MCP process directly for diagnosis, run:

```sh
.agents/scripts/start-athena-mcp.sh
```

The server speaks MCP over stdio, so a direct invocation waits for a client connection. Stop it with Ctrl-C. The registered `cerebrum` server provides `get_current_attention`, `list_records`, `read_note`, and `search_notes`.

## Terminal CLI

The project command is implemented in [`bin/cerebrum`](../../bin/cerebrum), with a user-level command at `~/.local/bin/cerebrum` so it can run from any working directory. Use `cerebrum --help` or a command's `--help` for the current syntax. `attention`, `list`, `read`, and `search` call the same Athena-owned functions as the MCP server.

`cerebrum update record <folder-name>` starts a one-shot `codex exec` review for one canonical Project or Area note. For example, `cerebrum update record perseus` resolves the `Perseus` Area by folder name, gives that Codex process write access to the live vault, and asks it to use the Project/Area skill, preserve source links, and edit only that record. It does not open the interactive Codex terminal UI, but it requires Codex CLI on `PATH`. The workflow cannot write to Google Workspace; it returns any mapped Sheet target and proposal for a separate approved write.

`cerebrum update record <folder-name> --set FIELD=VALUE` keeps the direct scalar-metadata update path. Record names match their folders case-insensitively; a vault-relative canonical path is also accepted. Repeat `--set` for multiple fields. Supported fields are `status`, `priority`, `intention`, `next_action`, `due_date`, and `review_date`; `last_updated` is set automatically. `--dry-run` validates and previews the metadata update without saving. This mode cannot change resource notes or arbitrary Markdown.

Example: `cerebrum update record Corvus --set status=active --set 'next_action=Review the current queue'`.

`cerebrum update corvus` runs the Corvus skill through a one-shot `codex exec` process. It reads the live protocol, uses the configured read-only `cerebrum mail` and `cerebrum drive` commands for current sources, and may update existing canonical Markdown records. It does not perform Google Workspace writes; mapped Sheet proposals are left for an explicit write command. This workflow also requires Codex CLI on `PATH`.

### Read Google correspondence and resources

The optional Google commands use read-only Gmail and Drive scopes plus the Google Sheets read/write scope. Google’s Sheets scope covers the account’s accessible spreadsheets; the CLI narrows each write to an exact file ID, tab, and cell range, shows the change, and requires typing `YES`. It can write native Sheets only; Google Docs remain read-only until a separate previewed writer is added. Configure the OAuth Desktop client JSON kept outside the repositories, then grant these scopes in a one-time browser consent:

```sh
cerebrum google configure --oauth-client ~/.config/athena/cerebrum/client_secret.json
cerebrum google auth
```

The configured path is recorded under `~/.config/athena/cerebrum/config.json`; the OAuth token is stored in `token.json` in that directory, with owner-only file permissions and a private directory. The client JSON itself is not copied. Auth is only initiated by the explicit `google auth` command. Corvus workflow sessions may use the read commands if already configured; otherwise sources remain unverified.

```sh
cerebrum mail search 'from:example@gmail.com after:2026/01/01' --limit 20
cerebrum mail search 'newer_than:2d' --limit 20
cerebrum mail thread THREAD_ID
cerebrum drive search 'Swan referral'
cerebrum drive folder DRIVE_FOLDER_ID
cerebrum drive read-doc GOOGLE_DOC_FILE_ID
cerebrum drive sheet SPREADSHEET_ID --tab 'Lucian Capture' --range A1:Z50
cerebrum drive sheet SPREADSHEET_ID --tab SMS --after 2026-12-21
cerebrum drive write-sheet SPREADSHEET_ID --tab Status --range A2:E2 --values-json '[["Topic","Verified status","Next action","Source","Checked"]]'
# For write-record, provide a JSON matrix matching the selected record's mapped range.
cerebrum drive write-record RECORD --values-json "$VALUES_JSON"
```

`drive folder` lists up to 100 direct children of a folder. `drive read-doc` reads native Google Docs. `drive sheet` reads native Google Sheets and `.xlsx` workbooks; `--after YYYY-MM-DD` keeps the header and rows whose first cell has an ISO date on or after the cutoff. `drive write-sheet` requires an exact native Sheet ID, tab, explicit bounded range, and rectangular JSON values. `drive write-record` resolves the Sheet ID, tab, and range from the selected record's `Resources/Drive-Folders/<record>-drive-folder.md` frontmatter (`status_sheet_id`, `status_sheet_tab`, and `status_sheet_range`). Both write commands display current and proposed values and require typing `YES`; if the range already matches, they report `already_current` without writing. The CLI rechecks the revision and selected cells before writing, then reads the range back. Sheets does not support an atomic revision precondition for this request, so a concurrent edit can still race the write. These commands do not create files or infer a write target from a folder listing.

The `write-sheet` example above is a syntax example only; replace its values with the approved content for the named range. `write-record` requires a matrix matching the full mapped range. Workspace reads use OAuth configured outside the repositories. Google Sheets writes use the separate Sheets scope and the per-operation preview and confirmation.

## Validate The Vault

Run these scripts from Athena:

```sh
python3 .agents/scripts/check-cerebrum.py ~/Obsidian/Cerebrum
python3 .agents/scripts/check-cerebrum-links.py ~/Obsidian/Cerebrum
```

The first validates canonical record metadata and local links. The second checks Markdown and Obsidian links. Both reject an archive or parent directory as the vault root. The checks adapt the archived Cerebrum-Arc `check-cerebrum.py` and `check-links.py` scripts to the live vault path conventions.

## Safety And Source

The server adapts the separation of vault access, tool registration, and read-only scope used by [Markdown Vault MCP](https://github.com/pvliesdonk/markdown-vault-mcp), whose project declares an MIT license. Athena's server code is a small independent implementation and does not copy the reference server. The skills adapt internal workflows from archived Cerebrum-Arc. The server itself exposes no write or Git-sync capability. Its path checks reject paths outside the live vault and symlink traversal. It excludes the archive and noncanonical Project/Area notes, including Absentia/Absent Light.

This is a developer-machine MVP, not a hosted service. Reads and keyword searches walk the small allowed record set on demand; there is no persistent index, semantic search, or Git sync. Sync remains behind a future Lucian runner.

## Cerebrum-Arc Archive Review

The `.agents.zip` archive includes capture, Project/Area, reviews, archive, writing and planning skills, plus link, heading, plain-text and vault validators. Athena now includes these skills adapted to current Cerebrum paths and fields. Record edits, archive moves, and external actions still require explicit user direction; the MCP server does not expose write tools. The validator suite checks metadata and links, then applies the archived heading and punctuation conventions with current Cerebrum's em dash and middle dot allowed.

The `.codex.zip` archive contains hooks that inject and check planning-with-files context at session, prompt, tool, compaction, permission, and stop events. Athena includes the adapted hooks in `.codex/hooks.json`, bound to Athena's `.planning/` directory. Codex requires project hooks to be reviewed and trusted before running them. [Current Codex hooks guidance](https://learn.chatgpt.com/docs/hooks)
