import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


CHECKER = Path(__file__).resolve().parents[1] / ".agents/scripts/check-cerebrum.py"


class CerebrumCheckTests(unittest.TestCase):
    def test_new_pointer_guard(self):
        with tempfile.TemporaryDirectory() as temporary:
            vault = Path(temporary) / "Cerebrum"
            vault.mkdir()
            def git(*args):
                subprocess.run(["git", "-C", vault, *args], check=True, capture_output=True)
            git("init", "-q")
            existing = vault / "Existing.md"
            existing.write_text("---\ntype: directory-file\n---\n# Existing\n")
            changed = vault / "Changed.md"
            changed.write_text("---\ntype: note\n---\n# Changed\n")
            git("add", ".")
            git("-c", "user.name=Test", "-c", "user.email=test@example.invalid", "commit", "-qm", "Initial")
            existing.write_text(existing.read_text() + "\nUpdated.\n")
            changed.write_text("---\ntype: directory-location\n---\n# Changed\n")
            (vault / "New.md").write_text("---\ntype: directory-file\n---\n# New\n")
            git("add", "Changed.md")
            command = [sys.executable, CHECKER, vault, "--check-new-pointers"]
            result = subprocess.run(command, capture_output=True, text=True)
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("Changed.md: new pointer", result.stdout)
            self.assertIn("New.md: new pointer", result.stdout)
            self.assertNotIn("Existing.md: new pointer", result.stdout)
            result = subprocess.run(command + ["--allow-pointer", "Changed.md", "--allow-pointer", "New.md"],
                                    capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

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
