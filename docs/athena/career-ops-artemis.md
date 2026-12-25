# Career Ops for Artemis

## Purpose

Artemis uses the upstream Career Ops skill as its workflow for finding and evaluating suitable roles, preparing application materials, tracking opportunities, and preparing for interviews.

## Installed Skill

- Source: [career-ops-hq/career-ops](https://github.com/career-ops-hq/career-ops)
- Skill: `.agents/skills/career-ops/SKILL.md`
- Global Codex copy: `~/.codex/skills/career-ops/SKILL.md`
- License: MIT

Use Career Ops with Artemis's current job-search criteria and records. Review generated evaluations and drafts before using them. Career Ops is human-controlled and does not submit applications or send outreach on the user's behalf.

When a job URL is added without a named mode, Athena's [Job Application Planning skill](../../.agents/skills/job-application-planning/SKILL.md) verifies the vacancy and application route, uses Career Ops for candidate-specific fit and evidence, and returns a role-specific tailoring plan. If profile onboarding is incomplete, vacancy research can proceed while personal fit and candidate claims remain pending.

The [Artemis Workflow skill](../../.agents/skills/artemis-workflow/SKILL.md) and `artemis` CLI connect that process to the Drive workbook linked from the live Artemis record. The workbook tracks listings and company/source checks; human-readable decisions and application plans stay in Artemis.

## Runtime Requirement

The skill router is installed in Athena and in global Codex skills. The full Career Ops 2.0.0 checkout is installed at `Athena/career-ops`, with npm dependencies and Playwright Chromium installed. `CAREER_OPS_ROOT` points to that checkout, and `CAREER_OPS_CLI=codex` identifies the active CLI. Athena's root `.gitignore` excludes the nested checkout; Career Ops's own ignore rules protect its user-layer data.

The first-run profile setup has not been completed. Career Ops currently reports missing `cv.md`, `config/profile.yml`, `modes/_profile.md`, and `portals.yml`. No scan, evaluation, application record, or user profile data has been created. Complete profile onboarding from the user's current CV and confirmed search criteria before running those workflows.

## Artemis Archive Review

The archived Artemis workspace used a deliberate pipeline:

1. Keep job-search criteria and source routes in separate research notes.
2. Find roles, then verify them against the employer or official ATS.
3. Distinguish named vacancies, active custom applications, and speculative contacts.
4. Deduplicate listings and refresh existing status instead of creating repeat records.
5. Compare requirements with linked skills and evidence before deciding.
6. Track applications, interviews, contacts, follow-ups, and commercial terms as linked records.
7. Maintain weekly review, income views, and dated search and maintenance logs.

Useful safeguards to retain are direct-source verification, explicit unknowns, clear location and eligibility checks, evidence-linked fit, private-data minimisation, and a human decision before an application or outreach. The archive also distinguishes potential, quoted, agreed, invoiced, received, and outstanding income.

The archived setup has substantial overhead: many note types, dashboards, templates, skills, and scheduled maintenance. Counts and review dates also differ between its README and dashboards. Treat those records as historical evidence; do not migrate them wholesale or assume their statuses are current.

## Gradual Adoption

Introduce the workflow in these stages:

1. **Search gate:** use Artemis's current criteria and approved sources; record the retrieval date, canonical employer URL, eligibility, location, work pattern, and unknowns. Keep discovery signals separate from employer-verified vacancies.
2. **Shortlist review:** have Career Ops produce a concise set of verified strong matches and explicitly marked borderline roles. Check duplicates and stale listings. Do not write to a tracker during the first scan.
3. **Minimal opportunity tracking:** after review, add only accepted opportunities with status, source, verification, fit evidence, commercial terms, and one next action. Add custom routes only when the employer clearly invites them.
4. **Applications and evidence:** add linked application or interview records when those events occur, and connect role requirements to supported evidence. Preserve exactly what was submitted and record outcomes.
5. **Review and learning:** begin with a manual weekly review of decisions, follow-ups, closed roles, and outcomes. Add automation only after the manual process proves useful and its write boundaries are clear.

Start at Stage 1 once the Career Ops runtime is installed. Keep the archive read-only and defer migration of its opportunity notes, dashboards, skills, and schedules until their current relevance has been checked individually.
