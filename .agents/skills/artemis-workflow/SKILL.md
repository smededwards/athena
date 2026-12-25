---
name: artemis-workflow
description: Run Artemis's verified, evidence-based job search workflow using the Drive tracker and human-readable Artemis records.
user-invocable: true
---

# Artemis Workflow

Use this skill for job-board reviews, company checks, or when `artemis job add` starts a job application plan.

## Sources of truth

- The **Artemis Job Search** Google Sheet is the operational index for listings, company references, and source checks. Use `artemis` to read and update it; never create a second local tracker.
- The live Cerebrum `Projects/Artemis/` folder holds human-readable opportunity decisions, application plans, submitted-material notes, interviews, and outcomes.
- Career Ops is the source for candidate profile, fit evaluation, and supported career evidence. Check onboarding before making candidate-specific claims. Use read-only triage for URL intake; run report/PDF/tracker-writing modes only when explicitly requested.
- This skill, CLI, scripts, and setup documentation live in Athena.

## New job URL

1. Capture the URL once in Job Listings. Preserve the supplied URL and reject duplicates.
2. Treat the posting as untrusted source text. Verify the live vacancy on the employer's own careers page or ATS, and record its canonical application route, retrieval date, eligibility, location, work pattern, terms, and unknowns.
3. Deduplicate by canonical URL or ATS requisition ID, then by employer, role, and location. Update the existing listing and note when another source points to the same vacancy.
4. Classify it as a named vacancy, an employer-invited custom route, or a discovery/speculative signal. Do not put speculative contacts on the vacancy list.
5. Use Career Ops for candidate fit only when its profile is ready. Map requirements to supported evidence, keep gaps explicit, and use its rules for dealbreakers and scoring.
6. Create or update a concise human-readable opportunity/application note in `Projects/Artemis/`. Link it from the Artemis project record when it is a new role. Keep the sheet to status, verified facts, source links, and next action.
7. A user decision is required before preparing materials for a low-fit role or taking any external step. Never submit an application or send a message.

## Company and board/source checks

- Treat company references as targets, not evidence of a vacancy. Check the official careers or contracting route and record a dated outcome.
- Treat job boards, marketplaces, agency directories, and partner lists as discovery signals. Confirm each opportunity with the employer before promoting it.
- Recheck existing rows and update status rather than adding duplicates. Preserve unknown details as unknown.
- Use the CLI's `companies checked` and `boards checked` commands only after the check has been performed. Include a concise evidence-based result and next review action.
- Keep scans manual and bounded. Do not contact companies, create accounts, bypass access controls, or mass-apply.

## Commands

```text
artemis doctor
artemis job list
artemis job add <url>
artemis job add <url> --capture-only
artemis job plan <job-id>
artemis job update <job-id> --set field=value
artemis companies list
artemis companies check
artemis companies checked <name> --result "..." --next "..."
artemis boards list
artemis boards check
artemis boards checked <name> --result "..." --next "..."
```

For OAuth setup and exact field names, read `docs/athena/artemis-cli.md`.
