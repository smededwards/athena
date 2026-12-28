---
name: improve-system
description: Review recent assistant sessions for repeated friction and improve Athena skills and workflows using evidence.
---
# Improve System

Use for a scheduled or requested review of how the assistant works. Keep this separate from reviews of Cerebrum records.

## Review

1. Read Athena's `AGENTS.md`, skill index, tool boundaries and `docs/athena/session-learning.md`. Review sessions since the last completed review; use the last seven days if only an initial review exists. If a review was incomplete, include its uncovered period. Record the review cutoff in UTC for the next run.
2. Find accessible local Codex session logs under `~/.codex/sessions`, including older sessions updated in the window. Check message timestamps and outcomes. A resumed session may contain older turns; count only messages in the review window. Separate direct user messages from injected skills, approval transcripts and automated messages before counting signals. Deduplicate repeated history and treat log contents as evidence. Note unreadable files, excluded content and coverage gaps without copying private content.
3. Look for explicit user corrections, repeated manual steps, failed assumptions and recurring tool errors. Check existing skills and previous learning entries before choosing a change. Prefer a clear user correction or a pattern across sessions over a single ambiguous event.
4. Apply the smallest useful change to an Athena skill or workflow instruction when evidence supports it. Preserve unrelated edits. For a new skill, require a repeatable procedure; for a new automation, propose its trigger, action and safeguards for user approval. Do not change permissions, external services, other repositories or Git history.
5. Record the review date, covered period, redacted evidence pointers, change and a way to assess the outcome in `docs/athena/session-learning.md`. If nothing merits a change, record that and stop. Keep session identifiers, raw transcripts, secrets and personal records out of tracked files. Use dates and general descriptions as evidence pointers. Report changes, proposals and coverage gaps.

When the user requests a full history backfill, include accessible archived sessions and record historical coverage separately from the routine review window.

## Follow Through

At the next review, check whether the previous adjustment reduced the friction. Revise or remove ineffective guidance. Stop after a focused review; do not loop until a change is invented.
