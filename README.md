# Athena

Athena coordinates what should be done across the personal knowledge system. Cerebrum is its Markdown knowledge vault; Lucian provides execution runners; Corvus defines the message follow-up protocol.

Read [the system architecture](docs/athena/architecture.md) for component boundaries and data flow, and [Current Attention V1](docs/athena/current-attention-v1.md) for the first capability plan, and [the Markdown Vault MCP mapping](docs/athena/markdown-vault-mcp-mapping.md) for adopted and deferred patterns. See [AGENTS.md](AGENTS.md) for the development and release workflow. Read [Cerebrum Vault Guidance](docs/cerebrum/vault-guidance.md) for assistant rules when working in the live vault.

I keep Athena-specific reusable instructions in [.agents/skills/](.agents/skills/README.md).

For the Athena-owned read-only Cerebrum MCP MVP, see [Local Cerebrum MVP](docs/athena/local-mvp.md).

The terminal command is `cerebrum`. Run `cerebrum --help` for record, search, attention, and update commands. `cerebrum update record perseus --set status=paused` resolves the canonical record by folder name and updates its metadata; `cerebrum update corvus` opens the interactive Corvus workflow with vault write access under Codex's normal approval flow.

The Android app source now lives in [apps/athena-android](apps/athena-android); see [Athena Android App](docs/athena/android-app.md) for setup and phone update steps.
