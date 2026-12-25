"""Check both Codex-backed update commands select Cerebrum's model."""

import runpy
import unittest
from pathlib import Path
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
COMMAND = runpy.run_path(str(ROOT / "bin" / "cerebrum"))


class CerebrumModelTests(unittest.TestCase):
    @patch.dict(COMMAND["launch_workflow"].__globals__, {"project_settings": lambda *_: (ROOT, "test-model")})
    @patch.dict(COMMAND["launch_record_workflow"].__globals__,
                {"resolve_record": lambda _: "Projects/Test/Test.md"})
    @patch("subprocess.run")
    @patch("shutil.which", return_value="/fake/codex")
    @patch("athena_mcp.safe_note", return_value=(Path("/vault/Projects/Test/Test.md"), "Projects/Test/Test.md"))
    def test_update_commands_use_configured_model(self, safe_note, which, run):
        self.enterContext(patch("athena_mcp.vault_root", return_value="/vault/Cerebrum"))
        model = "test-model"
        for launch, argument in ((COMMAND["launch_workflow"], "corvus"),
                                 (COMMAND["launch_record_workflow"], "test")):
            with self.subTest(argument=argument):
                launch(argument)
                command = run.call_args.args[0]
                self.assertEqual(command[command.index("--model") + 1], model)
                self.assertEqual(command[command.index("-C") + 1], str(ROOT))
                self.assertEqual(command[command.index("--add-dir") + 1], "/vault/Cerebrum")


if __name__ == "__main__":
    unittest.main()
