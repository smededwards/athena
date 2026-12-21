---
name: cerebrum-attention
description: Summarize active and paused Cerebrum Projects and Areas that need attention using explicit record metadata.
---
# Cerebrum Attention

Use this skill when asked what needs attention in the live Cerebrum vault.

## Inputs

- The current date, used as the anchor for due and review dates.
- The connected read-only Cerebrum MCP server.

## Steps

1. Use `list_records` for active and paused canonical Projects and Areas. Use `read_note` when a full record needs inspection.
2. Use frontmatter fields as the source of status, priority, next action, due date and review date. Do not infer these values from prose.
3. Include active and paused records. Surface active records overdue or due within seven days, active Projects with a `next_action`, Areas due for review, paused records whose `review_date` has arrived, and records missing required metadata.
4. A record may appear in more than one lane. Keep lane counts independent and do not add them as a unique total.
5. Return lane counts and up to three records per lane, with each record linked by its vault-relative path. State the anchor date and any unavailable or malformed metadata.

## Boundaries

- Read only canonical Project and Area records for this workflow.
- Do not read `Cerebrum-Arc`, create or modify notes, or run external actions.
- If a required read or search tool is unavailable, report the limitation instead of guessing.

## Source

Adapted from the internal archived Cerebrum-Arc Project/Area and review workflows. No third-party skill text was copied.
