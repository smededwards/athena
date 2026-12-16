# Athena System Architecture

## Purpose

I use Athena to decide what work should be done and coordinate the tools that carry it out. I keep the system AI-agnostic and keep personal knowledge separate from application code and operational runners.

## System Roles

| Name | Responsibility | Canonical Home |
| --- | --- | --- |
| Athena | The authority that decides or authorizes what should be done. The Android app is Athena's user-facing interface. | This repository and the Android app |
| Cerebrum | My Obsidian knowledge base. I keep knowledge and durable records as Markdown. | The live Cerebrum vault |
| Lucian | Bespoke runners that perform specific operations through the Android app, Google Drive and other integrations, then return their results. | Lucian's code repository |
| Corvus | The protocol that defines how I review and follow up on calls, texts and emails. | Documented as a protocol; operated through Athena and Lucian |

Cerebrum-Arc is a preserved archive. Athena and Lucian must not index, search or sync it.

## Inspiration

I use Markdown Vault MCP as the primary reference for how Athena is structured, especially its skills, scripts, agent guidance, documentation and tests. I adapt its patterns to Athena rather than assuming its code or full feature set belongs here.

I use Second Brain MCP as a key reference for organizing Cerebrum. Kepano's Obsidian vault, official Obsidian Skills, Obsidian Wiki, Obsidian templates and Obsidian Releases are additional references. I consult Tolaria and other systems when they address a need that the primary reference does not cover.

## Operating Flow

1. I make a request or Athena receives a captured event.
2. Athena determines what operation is needed and whether it requires my approval.
3. When the operation concerns a communication follow-up, Corvus supplies the applicable workflow rules.
4. Athena sends a specific approved operation to the appropriate Lucian runner.
5. The runner performs the operation and returns a success, failure or partial result.
6. Athena reports the result. I keep durable knowledge in Cerebrum and detailed operational records in their designated source systems, with links from Cerebrum when useful.

A protocol defines how work should be handled; it does not independently execute actions. A runner executes a specific request; it does not independently decide what work should be done.

## Safety And Data Boundaries

- I keep Markdown knowledge in Cerebrum and application code, reusable skills, agent files and scripts in their respective code repositories.
- Athena and Lucian access only the live Cerebrum vault, never Cerebrum-Arc.
- I review proposed changes before they are applied. External actions require the approval set by the relevant workflow.
- I keep one authoritative source for each operational record. Until that source is defined, Athena must not create competing copies of operation status or follow-up state.
- I make failures and partial completion visible. I do not report success unless the responsible runner confirms it.

## Open Design Decisions

- Which system owns Athena's operation queue, approvals, execution history and retry state?
- Does the Android app communicate with an Athena service, or invoke Lucian runners through Athena?
- Which reference projects provide code, and which provide patterns only?
- Which runtime and MCP transport will the first Athena implementation use?

I will resolve these decisions against the first end-to-end use case before adding integrations or creating empty project structure.
