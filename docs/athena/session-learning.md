# Session Learning

Record review coverage and evidence without copying private session content. Use the last completed review to determine the next review window.

## 2026-12-27 — Initial review

- Coverage: initial review only, using the current session's supplied history. The first scheduled run should review the full preceding seven days.
- Evidence: A prior device check distinguished phone delivery from watch vibration. A notification reaching the phone did not establish that the watch vibrated.
- Change: added the Improve System skill and its review process. For device integrations, distinguish delivery from the user's observed hardware result.
- Follow up: check whether future device handoffs state what was actually observed and identify any remaining user verification.

## 2026-12-27 — First Full Review

- Coverage: local session files modified during the preceding seven days. Scanned 219 JSONL files and identified 943 short candidate messages in 88 files after filtering obvious injected content. Long messages, attachments and other clients' history were excluded. Counts are screening estimates, not confirmed corrections.
- Evidence: a prior session shows the difference between notification delivery and the observed watch result. Existing device guidance covers this.
- Evidence: a prior session shows a correction to the requested delivery channel. Updated `AGENTS.md` to preserve the requested handover or draft format and channel.
- Evidence: automated approval transcripts and injected skill text appeared among user-role entries. Updated Improve System to separate these from direct feedback and deduplicate repeated history.
- Follow up: check whether delivery requests need fewer corrections and whether future reviews exclude repeated automated messages. No new automation was identified from this sample.

## 2026-12-27 — Historical Backfill

- Coverage: scanned all 1,212 accessible local session files, including archives, from 7 October through 27 December 2026. The index identified 155 interactive threads, 958 automated approval reviews and 99 subagent threads. Interactive threads yielded 7,761 candidate messages across 136 threads after filtering and within-thread deduplication.
- Method: screened message text for recurring patterns and checked representative exchanges and outcomes. Rechecked text in 34 oversized messages separately. Counts are estimates and can include pasted material. Tool output, attachments and other clients' history were not comprehensively analysed.
- Delivery and scope: a prior handover correction reinforced the existing delivery guidance. Requests for precise design and formatting recur across projects. Keep explicit conventions in the owning project guidance.
- Verification: a prior session shows repeated checks of actual device behaviour and requests for complete source coverage, including lines 2924–3635. Added a source and destination comparison rule for backfills. Device guidance already exists.
- Publishing and access: publishing and permission topics appeared across many threads. Automated approval results were mostly approvals. Denial rationales often mentioned authorization, destructive actions or disclosure. These results describe review decisions and cannot establish whether the underlying task failed.
- Follow up: look for fewer repeated requests for coverage or delivery changes. Check whether reviews distinguish direct feedback from automated text. Retain existing publishing workflows and verify the target branch and merge state when relevant.

## 2026-12-28 — Scheduled review

- Review cutoff: 2026-12-28 11:01:32 UTC. Use this as the next review start.

- Coverage: reviewed accessible local session files modified since 27 December UTC. The previous review recorded a date only, so this window overlaps it. Scanned 47 files, including 29 subagent files excluded from feedback counts. Found 179 candidate messages across 18 threads after basic filtering. Counts are estimates and may include pasted material.
- Evidence: a 27 December workflow review included a correction about preserving vendor-owned files and a clarification of project ownership. Earlier delivery and verification guidance remains relevant, but this overlapping sample cannot establish whether corrections have decreased.
- Change: clarified that resumed sessions can contain older turns and that only messages within the review window count. Kept session identifiers out of tracked evidence notes.
- Gaps: attachments, tool outputs and other clients' histories were not comprehensively reviewed. No new automation was justified.
- Follow up: compare corrections in the next non-overlapping review and check that older turns are excluded.
