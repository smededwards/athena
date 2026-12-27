import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


CHECKER = Path(__file__).resolve().parents[1] / ".agents/scripts/check-cerebrum.py"


class CerebrumCheckTests(unittest.TestCase):
    def test_folder_named_index_is_not_a_project(self):
        with tempfile.TemporaryDirectory() as temporary:
            vault = Path(temporary) / "Cerebrum"
            folder = vault / "Projects/Stylus/Poetry"
            folder.mkdir(parents=True)
            note = folder / "Poetry.md"
            note.write_text("---\ntitle: Poetry\ntype: index\n---\n# Poetry\n")
            result = subprocess.run([sys.executable, CHECKER, vault], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            note.write_text("---\ntitle: Poetry\ntype: unknown\n---\n# Poetry\n")
            result = subprocess.run([sys.executable, CHECKER, vault], capture_output=True, text=True)
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("canonical record needs type", result.stdout)


if __name__ == "__main__":
    unittest.main()
