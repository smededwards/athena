# Cerebrum Archive Review

The supplied Cerebrum-Arc ZIP is a historical snapshot. Review it alongside the live vault before proposing recovery. Keep the ZIP unchanged and keep assistant tooling in Athena.

## Findings

| Archived material | Current use |
| --- | --- |
| Knowledge schemas and templates | Compare with current vault guidance and record fields. |
| Decision logs and idea lists | Recover only decisions or ideas that still affect work. |
| Migration inventories | Recheck destinations, access, sources and verification before transferring material. |
| Project research and evidence | Compare with current priorities and verify dates before reuse. |
| Review examples | Use current attention metadata and review guidance. |
| Communication protocols | Check the current Corvus rules and source correspondence. |
| Architecture handovers | Use current Athena architecture and access boundaries. |
| Separate project repositories | Keep records and tooling with their owner. |

The historical capture, archive, project/area, review, writing and Corvus skills and validation scripts already have Athena equivalents. The archived hooks and automation are not installed or run by this review. Historical folder names and statuses do not establish current ownership.

## Compare

From Athena, run:

```sh
python3 .agents/scripts/compare-cerebrum-archive.py "/path/to/Cerebrum-Arc.zip" "$HOME/Obsidian/Cerebrum"
```

Add `--details` to list non-matching archive paths. The output can contain personal filenames, so keep it local. The tool compares Markdown bytes, excludes hidden directories and nested Git repositories, and never extracts or writes files. A matching path with changed bytes needs a content review. An archive-only path may have a differently named live equivalent even when the bytes differ.

Use the [Cerebrum Recovery](../../.agents/skills/cerebrum-recovery/SKILL.md) skill to review candidates. No external changes or record moves are authorised by the comparison.
