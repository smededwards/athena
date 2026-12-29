# Athena Skills

Reusable skills and their scripts live in Athena. Skills are workflow guidance; they do not grant permission for external actions or vault edits.

## Core Skills

- [Cerebrum](./cerebrum/SKILL.md) - review record ownership and scope with Five Principles.

- [Cerebrum Attention](./cerebrum-attention/SKILL.md) - summarize active and paused canonical Project/Area records.
- [Cerebrum Recovery](./cerebrum-recovery/SKILL.md) - compare an explicitly supplied historical archive with the live vault and propose scoped recovery.
- [Cerebrum Reading](./cerebrum-reading/SKILL.md) - search and read canonical records and Drive resource notes.
- [Capture](./capture/SKILL.md) - classify supplied material for the current Cerebrum structure.
- [Project and Area](./project-area/SKILL.md) - create or maintain canonical records.
- [Reviews](./reviews/SKILL.md) - prepare lightweight reviews using the current records.
- [Improve System](./improve-system/SKILL.md) - review session evidence and improve Athena skills and workflows.
- [Archive](./archive/SKILL.md) - review Archive candidates with explicit confirmation.
- [Corvus](./corvus/SKILL.md) - apply the communications follow-up protocol.
- [Career Ops](./career-ops/SKILL.md) - external MIT job-search router used by Artemis; the full career-ops runtime is a separate setup requirement.
- [Job Application Planning](./job-application-planning/SKILL.md) - verify a job URL, choose the application route, evaluate evidence through Career Ops, and plan role-specific tailoring.
- [Artemis Workflow](./artemis-workflow/SKILL.md) - run verified job, company, and source checks with the Drive tracker and human-readable Artemis records.

## Writing Skills

- [First Person](./first-person/SKILL.md) - use the writer's perspective only where the text is genuinely personal.
- [Humanizer](./humanizer/SKILL.md) - remove formulaic prose while preserving meaning and voice.
- [Grammar Check](./grammar-check/SKILL.md) - correct confirmed errors with minimal edits.

## Planning

- [Planning with Files](./planning-with-files/SKILL.md) - persist plans for substantial multi-step work in Athena.

The planning skill's Codex lifecycle hooks are configured in `.codex/hooks.json`. Plan files for Cerebrum work belong under Athena's `.planning/` directory, never inside the Cerebrum vault.

## Document conversion

- [MarkItDown](./markitdown/SKILL.md) - convert local documents to Markdown using the global CLI.

## Development

- [Karpathy Guidelines](./karpathy-guidelines/SKILL.md) - apply before coding, code review, or refactoring: surface assumptions, keep changes simple and surgical, and define verifiable success criteria.

Run `.agents/scripts/check-cerebrum-all.sh` to check canonical metadata, links, heading case, and plain-text characters in the live vault.
