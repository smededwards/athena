# Unified workflows

Run python3 .agents/workflows/route.py --cwd "$PWD" --task "short task summary"
from Athena. The router returns guidance and never executes project commands.

The public manifest covers Athena. To use a private project inventory, copy it
to projects.local.json in this directory. The local manifest takes precedence.
Keep private guidance and any migration inventory local and ignored.

Before adopting this in a checkout with a private projects.json, preserve that
file as projects.local.json and move it out of the way of the tracked manifest.
Keep any local library files referenced by the private manifest.

Run python3 .agents/workflows/validate.py and
python3 -m unittest discover -s .agents/workflows -p 'test_*.py' to check changes.
Use --sources for additional checks against locally installed source files.
See LEARNING.md for the boundary on recording corrections.
