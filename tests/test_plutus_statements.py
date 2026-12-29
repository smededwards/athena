import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / ".agents" / "scripts"))
from plutus_statements import convert, csv_rows


class StatementTests(unittest.TestCase):
    def test_rows(self):
        self.assertEqual(list(csv_rows("| Date | Amount |\n| --- | ---: |\n| 01/02 | £12 |\nA  B")),
                         [["Date", "Amount"], ["01/02", "£12"], ["A", "B"]])

    @patch("plutus_statements.subprocess.run")
    def test_conversion_preserves_source_and_existing_output(self, run):
        run.return_value = subprocess.CompletedProcess([], 0, "Date  Amount\n01/02  £12\n")
        with tempfile.TemporaryDirectory() as directory:
            source = Path(directory) / "statement.pdf"
            source.write_bytes(b"synthetic")
            output = convert(source)
            self.assertEqual(output.read_text(encoding="utf-8"), "Date,Amount\n01/02,£12\n")
            with self.assertRaises(FileExistsError):
                convert(source)
            self.assertEqual(source.read_bytes(), b"synthetic")
            run.assert_called_once()

    @patch("plutus_statements.subprocess.run")
    def test_empty_extraction_does_not_create_output(self, run):
        run.return_value = subprocess.CompletedProcess([], 0, " ")
        with tempfile.TemporaryDirectory() as directory:
            source = Path(directory) / "statement.pdf"
            source.touch()
            with self.assertRaises(ValueError):
                convert(source)
            self.assertFalse(source.with_suffix(".csv").exists())


if __name__ == "__main__":
    unittest.main()
