# Markdown Vault MCP Feature Mapping

## Purpose

I use [Markdown Vault MCP](https://github.com/pvliesdonk/markdown-vault-mcp) as Athena's primary architectural reference. I adapt its capabilities to my rules for Cerebrum, Athena, Lucian and Corvus; I do not copy the upstream feature set or implementation wholesale.

The upstream project separates a reusable vault API from its MCP server, with reader, index, graph, writer and Git capabilities. Its documentation covers metadata-aware search, per-folder conventions, change tracking, guarded writes, Git sync, local and hosted transports, and deployment security. I use those boundaries as the comparison frame. See the upstream [tool reference](https://pvliesdonk.github.io/markdown-vault-mcp/latest/reference/tools/), [vault API](https://pvliesdonk.github.io/markdown-vault-mcp/latest/reference/api/vault/), [Git integration](https://pvliesdonk.github.io/markdown-vault-mcp/latest/use/git-integration/) and [security model](https://pvliesdonk.github.io/markdown-vault-mcp/latest/security-model/).

## Capability Mapping

| Markdown Vault MCP Capability | Athena Decision | First-Slice Scope | lucian-mcp Prototype |
| --- | --- | --- | --- |
| Vault core separated from MCP transport | Adopt the boundary. Keep Cerebrum access and attention rules testable outside the protocol adapter. | Required | Logic and MCP handlers currently share a small package; no clear core API yet |
| Vault root and configuration | Adapt to one configured live Cerebrum vault, an external state/index path, explicit exclusions and sync policy. Never include Cerebrum-Arc. | Required | Has a local YAML config and exclusions; no convention inheritance |
| Reader tools: search, read, list and metadata filters | Adopt a complete read-only surface with canonical vault-relative paths, explicit structured filters and compact contextual results. | Attention uses the reader; full read-only surface follows in the same planned v1. | Has `read_note` and keyword `search_notes`; lacks list, metadata query, filters, pagination and context APIs |
| Indexing and freshness | Adopt persistent indexing outside the vault, incremental hash reconciliation and observable freshness. Start with keyword search; defer embeddings. | The attention lane query must use explicit metadata. Add the keyword index before broader search use. | Scans Markdown files on each call; has no persistent index, incremental reconciliation or file watcher |
| Folder conventions | Adopt root-to-child inheritance and child overrides. Adapt the convention content to the user-selected machine-readable YAML format for attention and conflict safety. | Required for records, exclusions and sync-conflict policy. Keep the convention filename undecided until selected. | Has only global exclusions; no per-folder conventions |
| Graph tools: backlinks, outlinks, broken links and paths | Adopt structured relationship results. Support wikilinks and Markdown links, aliases and heading targets. Validate external URLs only on explicit request. | After attention and core reading are stable. | Not present |
| Writer tools and optimistic concurrency | Adopt previews, guarded paths, stale-change detection and explicit change proposals. Do not expose direct note writes in the first slice. | Preview-only diffs; no automatic apply. | Not present |
| Git synchronization | Keep sync separate from reading and attention. Adapt only the agreed safe pull behavior; no automatic commits or pushes. Delegate execution to a Lucian runner. | `sync_vault` diagnostic and synchronization before attention reads. | Has direct Git status/fetch/pull code in the MCP server; local dirty worktree is blocked, but conflict and primary-branch behavior need review against the agreed policy |
| Attachments | Keep attachments outside the Markdown index and attention view. Treat migration to Google Drive as a separate, explicitly approved Lucian workflow that preserves Drive links in notes. | Excluded from this slice. | Not present |
| MCP resources, prompts and jobs | Adopt only when they solve a concrete client need. Put reusable operating instructions in `.agents/skills`; keep protocol decisions in Athena and Corvus. | No broad prompt or job framework. Add bounded background jobs only if a real operation needs them. | No resources, prompts or job handling |
| MCP Apps and visual browser views | Use the Athena Android app for Athena's user-facing experience. Borrow interaction patterns only where useful; do not make MCP Apps a dependency. | No MCP App UI. Return structured attention data for clients. | No UI |
| Local and hosted transports | Keep the tool contract transport-neutral. Use local stdio for development if it remains the simplest test path. The phone/off-computer requirement needs a reachable authenticated service, likely HTTP; hosting remains undecided. | Validate the contract locally, then decide deployment before phone integration. | Uses local stdio only |
| Authentication and deployment security | Adopt least privilege, explicit vault boundaries, secret separation, and authenticated TLS for any remote service. A remote MCP caller gets only the tools exposed by that service. | Local development is restricted to the configured vault. Remote exposure waits for an authentication and hosting plan. | No HTTP transport or remote authentication |
| Diagnostics and operational state | Adopt structured errors, sync/index status, timestamps and warnings. Keep logs metadata-only and bounded. | Required for attention and sync results. | Returns some sync status and stores a last-known summary; no protocol versioning or bounded operational log |

## Athena's Architecture From This Mapping

I use Athena as the harness for the system. The MCP server is one interface into Athena, not the whole product. Obsidian is where I review my life dashboard; the Athena Android app handles capture, operational status and approvals.

1. **Workflow Harness** receives MCP calls, app actions and scheduled triggers. It loads skills and context, coordinates steps, applies permission and approval rules, records run state, and reports success or failure. Athena owns workflow definitions, schedules, approvals and execution history.
2. **Model Adapter** gives workflows a provider-neutral interface. Each workflow or agent selects a configured model profile; a subagent can use a different profile and limited tool set. I start with explicit mappings and one simple agent per workflow before adding automatic routing or learning. OpenJarvis's separation of engine and agent abstractions is a useful reference, not a dependency.
3. **Vault Core** resolves the configured vault, exclusions and inherited YAML conventions. It provides safe Markdown reads, metadata validation, indexing, relationships and guarded change proposals.
4. **MCP Adapter** exposes stable tool schemas and machine-readable errors for AI clients. It calls the same harness and vault services as other Athena entry points.
5. **Obsidian Dashboard** uses Bases over Markdown properties to show current attention, projects and areas. It remains a view over Cerebrum records, not a second workflow database.
6. **Lucian Runner Interface** performs bounded Git synchronization and external integrations on Athena's request, returning structured results. Lucian does not choose or schedule the broader workflow.
7. **Corvus Protocol** supplies rules for communication follow-up; Athena applies those rules and delegates allowed collection or update actions to Lucian.

A schedule starts an Athena workflow. Athena decides what the workflow may do, asks for approval where required, then calls Lucian for external operations. The first attention workflow uses the Vault Core and Lucian sync interface; it does not need graph, attachment, embedding or writer execution capabilities to return its summary.

## Existing Prototype: Reuse Decisions

I use `lucian-mcp` to recover user-approved behavior and test scenarios, not as the architecture or authority for naming:

- **Attention builder:** use its lanes as an initial behavior checklist, then align each rule with the agreed metadata schema and folder conventions.
- **Vault path and Markdown parsing:** retain the intended canonical-path and best-effort metadata behavior, but add symlink-safe root enforcement and explicit exclusion coverage.
- **Search:** use the keyword result shape as a sketch. Replace repeated full scans with an external persistent index and incremental hash-based reconciliation.
- **Sync:** do not carry the Git commands into Athena's MCP handler. Define a Lucian runner contract and verify dirty-worktree, branch, divergence and conflict outcomes against the agreed policy.
- **Summary fallback:** preserve the 24-hour last-known-summary rule, but validate and atomically write the external state so partial writes cannot corrupt it.
- **Tests:** preserve the synthetic scenarios for lane membership, malformed frontmatter and path traversal; add coverage for exclusions, symlinks, stale summaries, convention inheritance, pagination, lane overlap and filters.

I choose implementation details only after this mapping. The prototype's TypeScript and local stdio are evidence that a local proof is possible, not a settled production stack or phone deployment architecture.

## Delivery Sequence

1. I keep this mapping and [Current Attention V1](current-attention-v1.md) as the design inputs.
2. I settle the remaining data and boundary details: convention filename, runner request/result schema, index storage and the local-to-remote transition.
3. I implement the Vault Core and attention capability using Athena's selected runtime, without copying unrelated upstream features.
4. I connect the Git sync tool through Lucian and validate error, conflict and stale-summary behavior with synthetic vault fixtures.
5. I add remaining read-only search, metadata and graph tools in dependency order.
6. I add preview-only change proposals after read and sync safety is proven.
7. I select hosting and remote authentication before the Android app depends on Athena being online.

## Features I Deliberately Defer

I defer semantic embeddings, attachment reads, automatic note writes, MCP Apps, broad prompt collections, external URL validation by default, and unrelated workflow frameworks. I add them only when a defined Cerebrum or Athena use case requires them.
