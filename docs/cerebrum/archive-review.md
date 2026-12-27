# Cerebrum Archive Review

Compare a historical vault ZIP with the live vault before proposing recovery. Keep the archive unchanged and keep assistant tooling in Athena.

## Review

Use the [Cerebrum Recovery](../../.agents/skills/cerebrum-recovery/SKILL.md) skill to compare candidate notes with current records. Check changed content and moved notes individually. Historical dates, status and permissions require a fresh check. Record the source, proposed destination and reason for each useful candidate.

## Compare

From Athena, run:

```sh
python3 .agents/scripts/compare-cerebrum-archive.py "/path/to/archive.zip" "$HOME/Obsidian/Cerebrum"
```

Add `--details` to list non-matching archive paths and exact content matches elsewhere. Output can contain personal filenames, so keep it local. The tool compares Markdown bytes, excludes hidden directories and nested Git repositories, and never extracts or writes files. Changed bytes require a content review. An archive-only path may have a differently named live equivalent.
