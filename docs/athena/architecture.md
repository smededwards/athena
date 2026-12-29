# Athena System Architecture

## Purpose

I use Athena as the harness for my personal system. It receives requests and scheduled triggers, loads the right skills and context, selects a model profile, applies approval rules, coordinates tools and runners, and records outcomes. I keep the system AI-agnostic and keep personal knowledge separate from application code and operational runners.

## System Roles

| Name | Responsibility | Canonical Home |
| --- | --- | --- |
| Athena | The harness and authority for workflows, skills, model selection, approvals, scheduling and execution state. The MCP server is one interface; the Android app is an operational interface. | This repository and the Android app |
| Cerebrum | My Obsidian knowledge base and life dashboard. I keep knowledge and durable records as Markdown, and use Bases to view attention. | The live Cerebrum vault |
| Lucian | Bespoke runners that perform specific operations through the Android app, Google Drive and other integrations, then return their results. | Lucian's code repository |
| Corvus | The protocol that defines how I review and follow up on calls, texts and emails. | Documented as a protocol; operated through Athena and Lucian |

Cerebrum-Arc is a preserved archive. Athena and Lucian must not index, search or sync it.

## Inspiration

I use Markdown Vault MCP as the primary reference for how Athena is structured, especially its skills, scripts, agent guidance, documentation and tests. I adapt its patterns to Athena rather than assuming its code or full feature set belongs here.

I use Second Brain MCP as a key reference for organizing Cerebrum. Kepano's Obsidian vault, official Obsidian Skills, Obsidian Wiki, Obsidian templates and Obsidian Releases are additional references. I consult Tolaria and other systems when they address a need that the primary reference does not cover.

## Operating Flow

1. A request, captured event or schedule starts an Athena workflow.
2. Athena loads the relevant skill, context and workflow policy, then selects a configured agent and model profile when reasoning is needed.
3. Athena checks permissions and approval requirements before each action. Corvus supplies the rules for communication follow-up.
4. Athena reads or proposes changes through the Cerebrum vault interface and delegates bounded external operations to Lucian runners.
5. Athena records the run status, results, warnings and any approval still needed.
6. I review life attention in Obsidian and use the Athena app for operational status, capture and approvals.

A protocol defines how work should be handled; it does not independently execute actions. A runner performs a bounded operation; Athena remains responsible for choosing, coordinating and reporting the workflow.

## Safety And Data Boundaries

- I keep Markdown knowledge in Cerebrum and application code, reusable skills, agent files and scripts in their respective code repositories.
- Athena and Lucian access only the live Cerebrum vault, never Cerebrum-Arc.
- I review proposed changes before they are applied. External actions require the approval set by the relevant workflow.
- I keep one authoritative source for each operational record. Until that source is defined, Athena must not create competing copies of operation status or follow-up state.
- I make failures and partial completion visible. I do not report success unless the responsible runner confirms it.

## First End-To-End Capability

I am starting with Current Attention: Athena synchronises the live Cerebrum vault through a Lucian runner, applies explicit metadata rules, and returns a compact attention summary with clear stale-data warnings. I define its scope, lane rules, metadata, sync safety and prototype migration in [Current Attention V1](current-attention-v1.md).

## Decisions For Later

- Which scheduler and hosting arrangement should run Athena workflows when the development computer is off?
- Which system owns the operation queue, approvals, execution history and retry state?
- Which production runtime, MCP transport and Android-to-Athena connection fit that use case?
- Which model providers and agent profiles should the first workflows support?
- Which reference projects provide code, and which provide patterns only?

I resolve these decisions against the first working attention slice before adding integrations or creating empty project structure.
