# Current Attention V1

## MVP Progress

The initial Athena-owned local MVP now provides read-only MCP tools for canonical Project/Area listing, note reads, keyword search and current attention. It scans records on demand and excludes noncanonical notes. It does not yet perform Lucian sync, persistent indexing or last-known-summary fallback; those remain part of the full V1 plan below.

## Purpose

I use Markdown Vault MCP as the primary architectural reference for Athena. I adapt its vault-access, indexing, tool-boundary, convention, Git-safety and deployment patterns to my requirements instead of copying its full feature set. The capability-by-capability decision is in [Markdown Vault MCP Feature Mapping](markdown-vault-mcp-mapping.md). I start with one capability: show me what needs attention in the live Cerebrum vault. I keep the first result compact and machine-readable so I can validate the MCP contract before building the wider Android experience.

## Reference-Led Design

I use the following Markdown Vault MCP patterns as the design baseline:

| Reference Pattern | Athena Adaptation | First-Slice Scope |
| --- | --- | --- |
| Separate reader, index, graph and writer responsibilities | Keep vault reading, attention queries, indexing, link analysis and any future writes behind separate capabilities | Reader, attention and the minimum index needed for attention; graph and writer capabilities later |
| A configured vault root, exclusions and explicit path checks | Restrict access to the live Cerebrum vault, reject path escapes and honor configured exclusions | Required |
| Frontmatter-aware filtering and folder-level conventions | Use explicit metadata and inheritable per-folder YAML conventions | Required; the convention filename remains undecided |
| Keyword search with an index, with semantic search as an optional extension | Start with persistent keyword search outside the vault and incremental refresh | Build after the attention contract is stable |
| Git as a separately controlled vault capability | Keep sync distinct from reads, refuse unsafe local states and report known failures | Required through the Lucian runner boundary |
| Local and hosted MCP deployment modes with an explicit security model | Keep the tool contract independent of transport and require authenticated HTTP if hosted | Defer the production transport decision until the local contract is validated |

I do not copy the upstream writer surface into the first slice. Athena's current attention capability is read-only; any later note changes need their own guarded proposal and approval flow.

## Component Boundaries

| Component | Owns | First-Slice Responsibility |
| --- | --- | --- |
| Athena | Workflow harness, MCP schemas, attention policy, approvals and run results | Start the attention workflow, coordinate vault reads and Lucian sync, then return structured results |
| Cerebrum | Markdown records and machine-readable folder conventions | Supply explicit frontmatter and the current knowledge records |
| Lucian | Bounded runners for Git, Android, Drive and other integrations | Perform the requested sync operation and return a structured result |
| Corvus | Communication follow-up protocol | No role in this slice |

I treat the existing `lucian-mcp` code as a behavior prototype, not Athena's architectural base. I first map its existing behaviors and tests against this reference-led design. I reimplement or adapt only the behavior that fits Athena's boundaries. The MCP surface and attention policy belong to Athena; Git synchronization belongs behind a Lucian runner interface. I do not preserve code only because it already exists.

## User Flow

1. I request current attention through an MCP client or Athena starts the workflow from another approved trigger.
2. Athena loads the attention skill and policy, then calls the Lucian sync runner once for that request context.
3. Athena reads eligible Markdown records from the configured live Cerebrum vault.
4. Athena parses explicit metadata and builds the attention lanes without inferring status from note prose.
5. Athena returns counts, the top items in each lane, sync status, timestamp and any warning.
6. If sync fails, Athena uses a last-known summary only when it is no more than 24 hours old. Otherwise it returns a structured error.

`sync_vault` remains available as a separate diagnostic tool. It reports the Git state and sync outcome; it does not create, commit, push, reset, stash or delete files.

## Attention Lanes

| Lane | Membership |
| --- | --- |
| Triage | Inbox captures with missing or `unprocessed` triage status |
| Due Or Overdue | Active records with a due date from overdue through seven days from the anchor date |
| Next Actions | Active records with an explicit `next_action` |
| Reviews Due | Active areas with `review_date` on or before the anchor date |
| Paused Items Returning | Paused records with `review_date` on or before the anchor date |
| Needs Metadata | Active projects or areas that lack fields required by their record type |

I allow an item to appear in more than one lane when it meets multiple rules. Lane counts are independent and must not be summed as a unique-item total. I sort each lane by priority, then due date, with undated records last. A no-filter call returns the lane counts and up to three top items per lane. Filters are explicit and composable; Athena never infers lane membership from prose.

## Required Metadata

I use the shared Cerebrum frontmatter fields `type`, `status` and `priority`, with these allowed values:

- `status`: `active`, `paused`, `completed` or `archived`
- `priority`: `critical`, `high`, `medium` or `low`
- Project: `next_action` and `due_date` while active
- Area: `review_date` while active
- Inbox capture: `captured_at` and `triage_status`
- Capture `triage_status`: `unprocessed`, `action`, `waiting` or `processed`

I use the nearest per-folder YAML convention file for attention requirements, exclusions and conflict-safety rules. Child convention files inherit parent settings and may override them. I report incomplete or malformed metadata in `Needs Metadata` or as a parse warning; I do not silently invent values.

## Synchronisation And Failure Rules

- I use the configured primary branch, normally `main`, and attempt sync before attention reads.
- I refuse to pull when the local worktree has uncommitted changes.
- I may accept non-overlapping changes and predictable metadata conflicts only under the applicable folder conventions. I leave an approved merge staged for inspection and report changed paths.
- I do not resolve ambiguous content conflicts automatically.
- I return a last-known attention summary with a warning after a sync failure only when it is at most 24 hours old. An older or invalid summary produces a structured error.
- I expose sync status, timestamp, changed-path counts and warnings. Logs contain operational metadata only, not note contents or personal records.
- I keep the persistent search index and last-known summary outside the vault. I refresh the index incrementally after sync and use file hashes to reconcile editor changes.

## MCP Surface

The first-slice tools are:

- `get_current_attention`: compact lane summary by default, with explicit composable filters when supplied
- `sync_vault`: sync diagnostic and guarded synchronization

The broader read-only surface follows after the attention contract is stable:

- `search_notes`: keyword search over active Cerebrum content by default, with explicit include and exclude paths, a default limit of 10, and cursor pagination
- `read_note`: one canonical vault-relative Markdown path
- Structured metadata, review-context and link-relationship queries

I return stable machine-readable schemas and error codes. I version protocol changes and keep compatible changes additive. I parse malformed frontmatter on a best-effort basis, but I surface its effect on attention results.

## Behavior Prototype Comparison

The existing `lucian-mcp` prototype records previously agreed behavior: a compact attention builder, a sync diagnostic, a Markdown reader, keyword search, local summary fallback and path checks. Its tests are useful seeds for expected behavior. I compare these against Markdown Vault MCP patterns before deciding what to retain.

The prototype does not define Athena's architecture. The behavior that remains needs to be implemented or adapted with:

- Athena naming and ownership for MCP server, configuration and schemas
- A Lucian runner boundary for Git synchronization
- Per-folder YAML conventions with inheritance and child overrides
- Verified symlink-safe path resolution and explicit exclusion handling
- A persistent external index with incremental hash reconciliation and file watching
- Stable protocol-versioned response schemas and machine-readable errors
- Validation for date and metadata values before they affect lane membership
- Safer summary writes, bounded metadata-only logs and the agreed sync conflict behavior
- Tests for stale summaries, dirty worktrees, branch divergence, exclusions, symlinks, convention inheritance, lane overlap and filters

## Delivery Order

1. Treat the Markdown Vault MCP architecture and security model as the baseline, then map Athena requirements onto its reader, index, graph, writer and Git boundaries.
2. Freeze the attention, metadata and sync contract in this document.
3. Compare the `lucian-mcp` prototype and tests against the design; record what to reuse, reimplement or discard.
4. Implement Athena's attention and reader capabilities behind the selected boundaries, with Git sync behind the Lucian runner interface.
5. Add convention loading, path safety, response schemas, index refresh and failure handling.
6. Validate the local MCP slice with synthetic vault fixtures and required CI.
7. Decide hosting and the Android-to-Athena connection before making the first slice available away from the development computer.

## Deferred Decisions

The current prototype uses TypeScript, Node.js and local stdio. I can reuse that stack for local development, but I have not committed to the production transport or hosting model. The Android app needs a reachable Athena service if it must work while the development computer is off. I will decide that after the local tool contract works and I can compare a hosted HTTP MCP with the service and privacy constraints.

The per-folder convention filename remains to be chosen.

The operation queue, approvals, execution history and retry state are outside this first slice. Current Attention reads and summarizes state; it does not create or change Cerebrum notes.
