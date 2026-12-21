---
name: grammar-check
description: Review current Cerebrum prose for confirmed errors while preserving meaning, links, metadata, and British spelling.
---
# Grammar Check

Use this skill to review Cerebrum text when requested or when a requested document edit needs a final grammar pass.

## Workflow

1. Read the complete requested text and its surrounding context.
2. Separate confirmed errors from style preferences or uncertain alternatives.
3. Make the smallest correction to confirmed errors only.
4. Preserve meaning, uncertainty, British spelling, intentional fragments, and supplied wording.
5. Keep YAML frontmatter, code blocks, inline code, file paths, links, identifiers, and structured content unchanged.

## Boundaries

- Do not rewrite prose for tone or remove formulaic patterns; use the Humanizer skill for that separate review.
- Do not resolve disputed facts, names, ratings, or decisions through grammar editing.
- Report missing context instead of guessing.
- Keep edits within the requested scope.

## Source

Adapted from the internal Cerebrum-Arc grammar-check skill for current Cerebrum and Athena documentation.
