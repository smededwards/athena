# Cerebrum Vault Guidance

This guidance lives in Athena because it directs assistant and tool work on the Cerebrum vault. Cerebrum itself remains a plain Markdown knowledge base for curated knowledge, decisions, instructions and brief actions.

## Purpose

Cerebrum is a personal knowledge base for curated knowledge, decisions, instructions and brief actions. Use plain Markdown so the vault works with any editor or assistant.

## Structure

- `Cerebrum.md` is the catalogue; `Dashboard.md` shows current attention.
- `Projects/` holds work with a defined outcome.
- `Areas/` holds ongoing responsibilities.
- `Resources/` holds durable references and read-only pointers to Google Drive records.
- `Protocols/` holds repeatable operating methods.
- `Inbox/` and `Journal/` may be added when there is a clear use for them.
- Preserve the existing unnumbered folder structure.

## Canonical Project And Area Records

Name each Project or Area note after its folder. Canonical Project and Area records use these required metadata keys: `title`, `type`, `created`, `last_updated`, `status`, `intention`, and `tags`. Use hierarchical tags such as `project/artemis` and `area/apollo`.

Project and Area records also use `priority`, `next_action`, `due_date`, and `review_date` for attention tracking. Use `active`, `paused`, `completed`, or `archived` for status and `critical`, `high`, `medium`, or `low` for priority. Keep one primary next action. Use due dates only for real deadlines and review dates for the next check. Leave unknown dates blank; verify dates before treating them as current.

## Connected Services Table

Each canonical Project, Area, and Protocol record has a `## Connected Services` table with columns for service, label/list, and link/path. Keep one row each for Google Drive, Gmail, Google Tasks, Google Calendar, Codex, local folder, GitHub, and Other. Prefill the direct link to its Drive folder and keep the corresponding Resource note linked from the table or record. Use visible placeholder links such as `[Add Gmail label](#)` and `[Add Gmail link](#)` wherever a label or destination still needs to be added; replace both the placeholder text and `#` target with the real value.

## Google Drive Resource Notes

Create one resource note per Project, Area, or Protocol Drive folder under `Resources/Drive-Folders/`. Mirror the local record paths under `Cerebrum/Areas/`, `Cerebrum/Projects/`, and `Cerebrum/Protocols/` in Drive. Keep Absentia/Absent Light out until it is ready to move properly. Use the seven required metadata keys plus `gdrive_id`, `mime_type`, `gdrive_path`, and `source`. Include a link to the canonical record and link each resource note from its canonical record. These notes point to Drive records and do not modify them. Do not run Drive sync or write logs to Drive without explicit user instruction.

## Attention Dashboard

Use `Bases/Attention.base` for the root Dashboard's four views: active next actions grouped by priority, active deadlines within seven days, active or paused reviews due, and active records missing required attention metadata. Exclude navigation files from the views. Moving a card between priority columns updates the source record.

## Recovery And Privacy Boundaries

Use `Cerebrum-New` as the source for selected current canonical Project and Area records. Recover only active or paused canonical records unless the user requests otherwise. Do not recover supporting notes as part of this tracker work. Keep Absentia/Absent Light out of the live vault until the user is ready to move it properly.

Treat `Cerebrum-Arc` as a historical snapshot. Consult it only when useful and leave it unchanged. Do not index, sync, or link to material outside the live vault as though it were live content.

Keep credentials out of the vault and limit sensitive details to what each note needs. Preserve source material and quoted text when recovering records. Review conflicting values individually and keep their sources visible.
