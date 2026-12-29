# Athena Development Guidance

## Git Workflow

- I develop changes on `dev`.
- I create feature branches from `dev` when a change needs its own review. I name branches with the Conventional Commit type, such as `feat/attention-view` or `fix/sync-status`.
- I open pull requests targeting `dev`.
- When my GitHub plan supports it, I protect `dev` and `main` with rulesets that require a pull request and the quality check, and block force-pushes and branch deletion. I do not require another reviewer for this single-maintainer repository.
- I create pull requests from the terminal with the GitHub CLI (`gh`). I do not use the Codex GitHub connector to open pull requests.
- I merge `dev` into `main` for releases. I do not develop directly on `main`.
- I use Conventional Commits for every commit, including pull request commits. I use the format `<type>(<optional scope>): <description>`.

## Releases

- I use Semantic Versioning for releases: `MAJOR.MINOR.PATCH`.
- I increment `MAJOR` for incompatible changes, `MINOR` for backward-compatible features, and `PATCH` for backward-compatible fixes.
- I create release versions from `main` and tag them `vMAJOR.MINOR.PATCH`.

## GitHub Repository Workflow

- I use `.github/workflows/quality.yml` as the required baseline check for pull requests to `dev` and `main`. It validates Markdown, Conventional Commit titles and commit subjects, and the required pull request labels. I add runtime-specific lint, test, type-check and build jobs when Athena's technology stack is chosen.
- I add exactly one Conventional Commit `type:*` label, at least one `area:*` label from `android`, `mcp`, `skills`, `integrations`, `corvus`, `docs`, `security` or `release`, and exactly one `semver:*` label from `major`, `minor`, `patch` or `none` to every pull request. I use `semver:none` when a change does not affect the released product.
- I create GitHub Releases for SemVer tags. The release workflow accepts only `vMAJOR.MINOR.PATCH` tags that point to commits on `main` and generates release notes using `.github/release.yml`.
- I use the issue forms and pull request template in `.github/` to record the problem, acceptance criteria, verification, safety impact and release impact.
- I keep real personal, health, call, text and email data out of code, fixtures, issues, release artifacts and workflow logs. I use synthetic or redacted examples.
- I give GitHub Actions only the permissions required by each workflow.
- I use Dependabot to check GitHub Actions dependencies weekly. I add other package ecosystems after Athena's runtime and package managers are selected.

## Skills

- I store Athena-specific reusable instructions in `.agents/skills/<skill-name>/SKILL.md`.
- I add a skill for a repeatable capability or decision procedure, not as a copy of personal knowledge, runner code or Corvus protocol rules.
- I document purpose, trigger, inputs, steps, safety boundaries and expected output.
- I keep skills AI-agnostic where practical and exclude credentials and private personal records.
- When I adapt an external skill, I record its source and license.
- For recurring session learning, use `.agents/skills/improve-system/SKILL.md` and record outcomes in `docs/athena/session-learning.md`.

## Development Principles

- I use KISS: choose the simplest clear solution that fully meets the requirement.
- I use DRY when it removes meaningful duplication. I keep similar code separate until there is a real shared responsibility.
- I use SOLID as practical guidance: keep responsibilities focused and interfaces small. I add abstractions only when they solve a current design or testing need.
- I use YAGNI: I do not add speculative features, options, configuration or infrastructure.
- I keep changes scoped to the request. I avoid unrelated cleanup and refactoring.
- I validate inputs at trust boundaries, preserve error handling that prevents data loss, and make failures visible and actionable.
- I define observable success criteria before implementation. For code changes, I run the narrowest relevant tests and checks, then the required CI before merge.
- I review the finished change against these principles before handoff.
- For device integrations, I distinguish delivery from the observed hardware result and identify any remaining user verification.
- When the user requests a handover or draft, I deliver it in the requested form and preserve the requested delivery channel.
- For data backfills, I compare the source and destination over the requested range and report any gaps or records I could not verify.

## Implementation Review

- Before implementing new code, I run the `karpathy-guidelines` skill. I state assumptions, keep the change focused, and define how I will verify it.
- When I am asked to prepare or open a pull request, I run the `ponytail:ponytail` skill against the proposed changes before creating the PR.
- I check that required CI passes before merging. If a check fails, I fix it or report the specific blocker.

## Cerebrum Vault Work

- Keep assistant guidance, plans, skills and scripts in Athena. Do not add these project artifacts to the Cerebrum knowledge vault.
- Read `.agents/skills/TOOL-BOUNDARIES.md` before using an Athena skill or tool on Cerebrum.
- Read `docs/cerebrum/vault-guidance.md` before changing live Cerebrum records or its Obsidian views.
- Keep user-facing Markdown knowledge records and the Obsidian Base configuration required by their Dashboard in Cerebrum.
- Keep all planning-with-files plans under Athena's `.planning/` directory, including plans for Cerebrum work.

<!-- athena-workflow-entry -->
## Athena workflow

For substantive tasks, route the target directory and a short, nonprivate task summary through Athena.

    python3 ~/Developer/athena/.agents/workflows/route.py --cwd "$PWD" --task "short task summary"

Read the selected guides, required skills and applicable project guidance. Load relevant candidate skills as needed. Athena owns shared guidance, scripts and hooks. Inspect native commands before running local checks. Ask before external scans, paid services, deployments, publishing or destructive changes unless already authorised.

If Athena is unavailable, follow the available project instructions and report the gap.

<!-- cerebrum-project-knowledge -->
## Project knowledge

For planning, tasks and project documentation, read the `project_knowledge` paths returned by the Athena router. Use the returned Cerebrum record and directory as context. A `context` kind indicates a broader reference. Keep executable configuration, public documentation and tool-dependent files in the repository.
