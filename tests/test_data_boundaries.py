import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / ".agents" / "scripts"))
import athena_mcp
import cerebrum_google


class VaultBoundaryTests(unittest.TestCase):
    def test_search_rejects_symlinked_resource_directory(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "Cerebrum"
            (root / "Resources").mkdir(parents=True)
            outside = Path(temp) / "outside"
            outside.mkdir()
            (outside / "private.md").write_text("private search term")
            (root / "Resources" / "Drive-Folders").symlink_to(outside, target_is_directory=True)
            with patch.dict(os.environ, {"CEREBRUM_VAULT": str(root)}):
                self.assertEqual(athena_mcp.search_notes({"query": "private search term"})["count"], 0)


class SheetWriteTests(unittest.TestCase):
    def test_changed_preview_does_not_write(self):
        with patch.object(cerebrum_google, "google_request", side_effect=[
            {"mimeType": "application/vnd.google-apps.spreadsheet"},
            {"sheets": [{"properties": {"sheetId": 0, "title": "Status"}}]},
        ]) as request, patch.object(cerebrum_google, "latest_revision_id", return_value="1"), \
            patch.object(cerebrum_google, "read_sheet", side_effect=[
                {"values": [["old"]]}, {"values": [["edited"]]},
            ]), patch("builtins.input", return_value="YES"):
            with self.assertRaisesRegex(cerebrum_google.GoogleError, "changed after"):
                cerebrum_google.write_sheet("id", "Status", "A1", [["new"]])
            self.assertEqual(request.call_count, 2)

    def test_write_uses_supported_batch_update_body(self):
        with patch.object(cerebrum_google, "google_request", side_effect=[
            {"mimeType": "application/vnd.google-apps.spreadsheet"},
            {"sheets": [{"properties": {"sheetId": 0, "title": "Status"}}]},
            {},
        ]) as request, patch.object(cerebrum_google, "latest_revision_id", return_value="1"), \
            patch.object(cerebrum_google, "read_sheet", side_effect=[
                {"values": [["old"]]}, {"values": [["old"]]}, {"values": [["new"]]},
            ]), patch("builtins.input", return_value="YES"):
            result = cerebrum_google.write_sheet("id", "Status", "A1", [["new"]])
            self.assertEqual(result["status"], "written_and_verified")
            self.assertEqual(set(request.call_args.kwargs["data"]), {"requests"})


if __name__ == "__main__":
    unittest.main()
