---
name: corvus
description: Apply the Corvus communications follow-up protocol using explicitly authorised sources and user-approved actions.
---
# Corvus

Use this skill when asked to review correspondence and follow-ups using Corvus. Read the canonical protocol at `Protocols/Corvus/Corvus.md` when the connected read-only Cerebrum server permits it or when the user provides it.

## Scope

Inspect only the sources named by the user and available through authorised connectors. The archived workflow mentions a Perseus Communications Log, Gmail, selected calendars, and Personal Google Tasks; confirm current source locations before relying on them. Keep a source watermark only if the current protocol or user-approved record defines one. Do not assume the legacy queue or Dashboard location still exists.

Do not send messages, make calls, mark messages as read, change labels, or delete records. Present proposals before creating or changing tasks, events, or drafts, and act only after approval for that specific action. Treat an unavailable source as unverified, not as evidence that no contact or event occurred.

## Required Record

For each candidate, I preserve:

- Person or relationship
- Channel
- Trigger
- Source record
- Last contact or attempted contact when known
- Next action
- Review date
- Due date when it is real and known
- Priority
- Sensitivity

I leave unknown values blank or mark them as unknown. I do not infer a person's intention from silence, a missed call, or an unanswered message.

## Review Process

1. I read the source record and confirm that the data belongs in the Corvus review.
2. I remove duplicates and preserve the source reference.
3. I classify the candidate as Needs A Reply, Needs A Follow-Up, Missed Contact, Waiting For Someone Else, or Review Later.
4. I write one clear next action when the evidence supports it.
5. I add a due date or review date only when the source supports it.
6. Prepare a source-linked candidate for the current Corvus record location. Do not assume the archived `Docs/Corvus-Review-Queue` path is current.
7. I check Google Calendar and Google Tasks for an existing event or task that covers the next action.
8. I propose a source-linked task or calendar event when I find an uncovered action or commitment. I create it only after I explicitly accept the proposal, and I use a task due date only when the source gives a real deadline.
9. For each actionable item that can be handled by email, I prepare a reply draft in the existing Gmail thread for my review. I use my first-person style, include only supported facts, ask a question when a decision or detail is unresolved, and preserve the thread subject and recipient.
10. I do not create a draft when the next action is a call, calendar event, or another non-email action. I do not send drafts or make calls.

## Safety Boundaries

- I treat candidates as prompts for review, not confirmed obligations.
- I keep sensitive details to the minimum needed for the decision.
- I do not expose restricted paths or full message content in summaries.
- I do not contact anyone automatically.
- I do not replace safeguarding, emergency, clinical, or legal processes.
- I preserve the Gmail message or Drive row link so I can check the source.
- Include source status and refresh time in any requested report. If a read fails, mark that source unavailable and report the limitation.

## Source

Adapted from the internal Cerebrum-Arc Corvus skill. Its legacy paths and integrations require confirmation against current sources before use.
