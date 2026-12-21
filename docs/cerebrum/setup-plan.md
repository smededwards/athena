# Cerebrum Setup

Plan how to put the new Cerebrum vault into working use, using `CODEX.md` as project input and keeping the archived `Cerebrum-Arc` as historical reference.

## In scope

- Adapt useful operating rules from `CODEX.md` to Cerebrum's existing scaffold and intended workflow.
- Plan the smallest useful setup and a way to verify it.
- Treat `Cerebrum-Arc` as a historical snapshot and consult it only when useful.
- Defer Absentia/Absent Light until it can be moved over properly.

## Findings

- `Cerebrum` is a clean Git checkout with a small scaffold and an `Absentia` submodule declaration.
- `Cerebrum-New` contains a substantially developed vault and `Cerebrum-Arc` is historical; neither is the live Git checkout.
- `CODEX.md` proposes a numeric PARA structure, mandatory frontmatter on every AI-edited note, automatic Inbox filing, outbound links, and Google Drive pointer notes.
- The current scaffold uses unnumbered folders and describes a lightweight Markdown knowledge base. Applying `CODEX.md` literally would change paths and metadata expectations across the vault.
- `CODEX.md` leaves unclear how its mandatory metadata applies to dashboards and indexes, and how Lucian can write Drive logs while Drive is read-only by default.
- `Absentia` is declared as a submodule; its project-specific privacy and editorial rules need to stay intact if recovered or initialized.

## Decisions

- Make tracking active work the first working use case.
- Include both Projects and Areas in that tracker.
- Use the five-field record model (`status`, `priority`, `next_action`, `due_date`, `review_date`) and four Attention views (action, deadline, review, and missing metadata).
- Seed the tracker with canonical Project and Area records selected from `Cerebrum-New`; active and paused records are eligible. Supporting notes are excluded from this first recovery.
- Carry over due and review dates only when verified against a current source; leave uncertain or stale dates blank.
- Include Drive folder pointers for canonical Project, Area, and Protocol records, with corresponding connected-service tables. Mirror the local record hierarchy under the root Drive `Cerebrum` folder.
- Adapt `CODEX.md` to the existing scaffold. Keep current folder names and choose rules that support the intended workflow.
- Treat `Cerebrum-Arc` as historical reference only; recover eligible records from `Cerebrum-New`.

## Design

Canonical Project and Area notes hold `status`, `priority`, `next_action`, `due_date`, and `review_date`. They also use the seven-key metadata contract from `CODEX.md`. Drive folder pointers for Projects, Areas, and Protocols live in separate Resource notes with the same contract plus `gdrive_id`, `mime_type`, `gdrive_path`, and source/link data where available. Each corresponding canonical note has a Connected Services table. Drive uses a root `Cerebrum` folder with `Areas`, `Projects`, and `Protocols` subfolders mirroring the local record paths, excluding Absent Light. Dashboards and catalogues keep specialized metadata.

The Attention Base has four views: active next actions grouped by priority, deadlines within seven days, reviews due for active or paused records, and active records missing required attention metadata. Unknown or unverified dates stay blank. Drive pointers are read-only.

## Implementation plan

1. Adapt Cerebrum guidance to preserve the existing unnumbered folder structure and define the metadata boundary, record fields, and read-only Drive rule.
2. Inventory canonical Project and Area records in `Cerebrum-New` with active or paused status. Exclude supporting notes and Absentia/Absent Light. Map selected records to the existing `Cerebrum` paths; verify current status, priority, next action, and any due/review dates before relying on them.
3. Recover the selected canonical records, add one Drive folder Resource note per Project, Area, and Protocol, and link each pointer from its canonical record. Leave dates blank when they cannot be verified.
4. Add the Attention Base and connect its four views from the root Dashboard.
5. Verify metadata and links, confirm only selected records and tracker files changed, and open the vault to confirm the views render and respond to field changes.

## Done when

- The Dashboard shows Projects and Areas in the four agreed views.
- Each recovered record has the agreed tracker fields and seven-key metadata; missing information is visible for review.
- Each Project, Area, and Protocol record has a separate, linked Drive folder pointer and a Connected Services table.
- No existing Drive files are changed and no automated sync is added. Absentia/Absent Light remains untouched.
- Dates in attention views are supported by current sources, and the views render correctly in Obsidian.

## Implementation outcome

- Recovered 18 canonical Project and Area records from `Cerebrum-New`; all 18 were active, with no paused canonical records found. The source records had no due dates and five review dates.
- Created a Drive hierarchy under the root `Cerebrum` folder with `Areas`, `Projects`, and `Protocols`, plus corresponding nested folders for 23 canonical records. Absent Light remains excluded.
- Created or updated 23 read-only Drive resource notes and added direct folder links to the Connected Services table in each corresponding Project, Area, and Protocol note. Placeholder links remain for Gmail, Tasks, Calendar, Codex, local paths, GitHub, and other services.
- Added the four-view Attention Base, linked it from the root Dashboard, and moved assistant guidance and this plan into Athena.
- Obsidian rendered the Attention Board with 16 active next actions. Deadline, review, and metadata views showed zero current results. Two Areas have no next action, so they do not appear on the action board.
- Static checks confirmed required metadata on all 23 Drive pointers, valid local links, and a table in each of the 23 corresponding notes. Drive folder readback confirmed the created folder names and parent structure.
- `Cerebrum-New` and `Cerebrum-Arc` were not modified. No existing Drive files were changed. No automated sync was added; Absentia/Absent Light remains untouched.

Planning and assistant guidance are maintained in the Athena repository: [Cerebrum Setup Plan](setup-plan.md) and [Cerebrum Vault Guidance](vault-guidance.md).
