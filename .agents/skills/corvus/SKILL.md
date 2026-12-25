---
name: corvus
description: Apply the Corvus communications follow-up protocol using explicitly authorised sources and user-approved actions.
---
# Corvus

Use this skill when asked to review correspondence and follow-ups using Corvus. Read `Protocols/Corvus/Corvus.md` from the live vault first; it defines the current protocol. Use this skill for the CLI workflow and treat unconfigured sources as unavailable.

## Scope

Inspect relevant Gmail and the Communications Log in the Corvus Drive folder when those sources are available. Start with targeted Gmail terms for the people, services, or record being reviewed; never dump the full inbox with `newer_than:2d` alone. Review the latest 48 hours first, then inspect older messages only when needed to resolve an open candidate. The log's first column is its event timestamp; use `cerebrum drive sheet <id> --tab SMS|Calls --after YYYY-MM-DD` to keep output to the relevant period. Do not print whole log tabs by default. Keep a source watermark only if the current protocol or a user-approved record defines one.

The Corvus Drive folder contains the Communications Log. Do not assume the archived queue or Dashboard exists. Put supported updates in the existing canonical Project or Area record that owns the information. If none exists, report the candidate in the requested review without creating a vault note or Workspace file. The CLI does not currently read Google Tasks or Calendar. Check those sources only if an authorised connector is available in the active Codex session; otherwise mark them unavailable.

Drive output is separate from source discovery. Communication logs and call files are sources, not output targets. Write only to an exact destination mapped in the corresponding Drive resource note; for a Sheet, the mapping must also name the tab and range. Before calling `cerebrum drive write-record`, show the user the source, exact target, current values, and proposed values, and get approval for that change. The command reads the target from the selected record's Drive resource note, requires typing `YES`, rejects a changed spreadsheet revision, and reads the values back. If no target is mapped, leave Drive unchanged and report the missing mapping. Do not create an output file without specific approval.

Do not send messages, make calls, mark messages as read, change labels, or delete records. Ask before creating or changing a Gmail draft, task, event, or Drive file. Treat an unavailable source as unverified, not as evidence that no contact or event occurred.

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
6. Update only an existing canonical Project or Area record when the candidate clearly belongs there. Preserve the direct Gmail or Drive source link. If no canonical record owns it, report the candidate without creating a queue or duplicate note.
7. I check Google Calendar and Google Tasks for an existing event or task that covers the next action.
8. I identify uncovered task or calendar actions in the review and ask before creating them. I use a task due date only when the source gives a real deadline.
9. For an actionable item that can be handled by email, I can propose a reply draft in the existing Gmail thread. I create it only after the user approves that specific draft. I use the user's first-person style, include only supported facts, ask a question when a decision or detail is unresolved, and preserve the thread subject and recipient.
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
