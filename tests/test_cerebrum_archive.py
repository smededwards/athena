import runpy
import stat
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile, ZipInfo


SCRIPT = Path(__file__).resolve().parents[1] / ".agents/scripts/compare-cerebrum-archive.py"
MODULE = runpy.run_path(str(SCRIPT))


class ArchiveComparisonTests(unittest.TestCase):
    def test_compares_paths_and_exact_content_without_extracting(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            vault = root / "Cerebrum"
            vault.mkdir()
            (vault / "same.md").write_text("same")
            (vault / "changed.md").write_text("new")
            (vault / "renamed.md").write_text("old name")
            (vault / ".hidden").mkdir()
            (vault / ".hidden/ignored.md").write_text("ignored")
            nested = vault / "nested"
            nested.mkdir()
            (nested / ".git").write_text("gitdir: elsewhere")
            (nested / "ignored.md").write_text("ignored")
            archive = root / "archive.zip"
            with ZipFile(archive, "w") as output:
                for name, content in {
                    "Arc/same.md": "same",
                    "Arc/changed.md": "old",
                    "Arc/old.md": "old name",
                    "Arc/only.md": "only",
                    "Arc/.hidden/ignored.md": "ignored",
                    "Arc/nested/.git": "gitdir: elsewhere",
                    "Arc/nested/ignored.md": "ignored",
                    "__MACOSX/Arc/._same.md": "ignored",
                }.items():
                    output.writestr(name, content)
            results = MODULE["compare"](MODULE["archive_notes"](archive), MODULE["live_notes"](vault))
            self.assertEqual(results, [
                ("changed", "changed.md", None),
                ("same-content-elsewhere", "old.md", "renamed.md"),
                ("archive-only", "only.md", None),
                ("same", "same.md", None),
            ])
            self.assertEqual(set(root.iterdir()), {vault, archive})

    def test_rejects_unsafe_and_duplicate_paths(self):
        for names in [("Arc/../bad.md",), ("Arc/file.md", "Arc/file.md")]:
            with self.subTest(names=names), tempfile.TemporaryDirectory() as temporary:
                archive = Path(temporary) / "archive.zip"
                with ZipFile(archive, "w") as output:
                    for name in names:
                        output.writestr(name, "text")
                with self.assertRaises(ValueError):
                    MODULE["archive_notes"](archive)

    def test_rejects_markdown_symlink(self):
        with tempfile.TemporaryDirectory() as temporary:
            archive = Path(temporary) / "archive.zip"
            entry = ZipInfo("Arc/link.md")
            entry.create_system = 3
            entry.external_attr = (stat.S_IFLNK | 0o777) << 16
            with ZipFile(archive, "w") as output:
                output.writestr(entry, "target")
            with self.assertRaises(ValueError):
                MODULE["archive_notes"](archive)


if __name__ == "__main__":
    unittest.main()
