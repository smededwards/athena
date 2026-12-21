---
name: cerebrum-reading
description: Search or read a requested note in the live Cerebrum vault through its read-only MCP connection.
---
# Cerebrum Reading

Use this skill when asked to find or inspect existing knowledge in Cerebrum.

## Steps

1. Use the connected server's `search_notes` tool with the user's terms and requested scope.
2. Use `read_note` only on relevant notes. Prefer canonical Project and Area records when the request concerns active work.
3. Give vault-relative Markdown paths for source notes and distinguish recorded facts from interpretation.
4. If a result is missing, ambiguous or outside the connected vault, say so plainly.

## Boundaries

- The MCP connection is read-only. Do not suggest that a change has been made to a note.
- Do not access `Cerebrum-Arc` as part of a live-vault search.
- Keep searches within the user's requested scope and avoid reproducing unrelated personal details.

## Source

Adapted from the internal archived Cerebrum-Arc capture workflow. No third-party skill text was copied.
