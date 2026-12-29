# Athena

Use [`bin/athena`](bin/athena) to launch a project with its configured Codex model. Define projects in [`projects.toml`](projects.toml); see [Project Agent Launcher](docs/athena/project-launcher.md) for setup, dry runs and model overrides.

Athena coordinates what should be done across the personal knowledge system. Cerebrum is its Markdown knowledge vault; Lucian provides execution runners; Corvus defines the message follow-up protocol.

Read [the system architecture](docs/athena/architecture.md) for component boundaries and data flow. [Current Attention V1](docs/athena/current-attention-v1.md) describes the first capability, and [the Markdown Vault MCP mapping](docs/athena/markdown-vault-mcp-mapping.md) records the patterns Athena uses. See [AGENTS.md](AGENTS.md) for the development and release workflow. Read [Cerebrum Vault Guidance](docs/cerebrum/vault-guidance.md) for assistant rules when working in the live vault. See [Archive Review](docs/cerebrum/archive-review.md) for historical recovery and comparison.

I keep Athena-specific reusable instructions in [.agents/skills/](.agents/skills/README.md).

For the Athena-owned read-only Cerebrum MCP MVP, see [Local Cerebrum MVP](docs/athena/local-mvp.md).

The terminal command is `cerebrum`. Run `cerebrum --help` for record, search, attention, Gmail, Drive, and update commands. `cerebrum update record <name>` and `cerebrum update corvus` run one-shot Codex CLI workflows without opening the interactive terminal UI. The deterministic `cerebrum update record <name> --set FIELD=VALUE` path updates supported scalar metadata directly. Google reads use an OAuth Desktop client configured outside the repositories; bounded Google Sheets writes use a preview, explicit `YES`, a stale-preview check, and readback. See [the local MVP guide](docs/athena/local-mvp.md) for commands and examples.

The Android app source now lives in [apps/athena-android](apps/athena-android); see [Athena Android App](docs/athena/android-app.md) for setup and phone update steps.
