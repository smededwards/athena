# Cerebrum Validation

I use Athena's metadata and link checker to review the live Cerebrum vault before relying on its attention views.

## Run The Check

From the Athena repository, I run:

```sh
python3 .agents/scripts/check-cerebrum.py /Users/smededwards/Obsidian/Cerebrum
```

The checker reads the named Cerebrum directory only. It refuses a parent directory and excludes archive directories, hidden Obsidian state, attachments and Git metadata. It does not edit notes or follow links outside the vault.

## What It Checks

- Canonical Project and Area filenames, allowed statuses and priorities, and required attention metadata.
- Local Markdown and Obsidian links, including wikilink aliases and heading targets. External URLs are left unchecked.
- An explicit case-insensitive README exclusion in each Obsidian Base.

The command exits with status 1 and reports paths and fields when it finds issues. It does not print note contents.
