"""Offline launcher checks: python3 -m unittest discover -s tests."""

import contextlib
import io
import runpy
import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

LAUNCHER = Path(__file__).resolve().parents[1] / "bin" / "athena"
MODULE = runpy.run_path(str(LAUNCHER))
main = MODULE["main"]
settings = MODULE["project_settings"]

class LauncherTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.config = self.root / "projects.toml"
        self.write_config()
        self.root_patch = patch.dict(main.__globals__, ATHENA_ROOT=self.root)
        self.root_patch.start()
        self.addCleanup(self.root_patch.stop)

    def write_config(self, project='directory = "."\nmodel = "project-model"'):
        self.config.write_text('[defaults]\nagent = "codex"\nmodel = "default-model"\n'
                               '[projects.athena]\n' + project, encoding="utf-8")

    def invoke(self, *args):
        with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
            return main(list(args))

    def test_model_precedence_and_relative_directory(self):
        self.assertEqual(settings(self.config, "athena", "override"), (self.root.resolve(), "override"))
        self.assertEqual(settings(self.config, "athena", None)[1], "project-model")
        self.write_config('directory = "."')
        self.assertEqual(settings(self.config, "athena", None)[1], "default-model")

    def test_invalid_settings(self):
        for project in ('directory = "missing"', 'directory = "."\nagent = "other"',
                        'directory = "."\nmodel = ""', 'directory = "."\nmodel = 3',
                        'directory = "."\nmodel = "--unsafe"', 'directory = 3'):
            with self.subTest(project=project):
                self.write_config(project)
                with self.assertRaises(ValueError):
                    settings(self.config, "athena", None)
        with self.assertRaises(ValueError):
            settings(self.config, "unknown", None)

    @patch("subprocess.run")
    def test_dry_run_never_launches(self, run):
        self.assertEqual(self.invoke("run", "athena", "Review", "--dry-run"), 0)
        run.assert_not_called()

    @patch("shutil.which", return_value="/fake/codex")
    @patch("subprocess.run", return_value=subprocess.CompletedProcess([], 7))
    def test_launch_and_failure_without_fallback(self, run, which):
        prompt = "Review; $(touch unwanted)"
        self.assertEqual(self.invoke("run", "athena", prompt, "--model", "override"), 7)
        run.assert_called_once_with(
            ["/fake/codex", "--ask-for-approval", "on-request", "exec", "--cd", str(self.root.resolve()),
             "--model", "override", "--sandbox", "workspace-write", "-"],
            input=prompt, text=True, check=False)

    @patch("shutil.which", return_value=None)
    def test_missing_cli(self, which):
        self.assertEqual(self.invoke("run", "athena", "Review"), 2)

    def test_bad_config_and_empty_prompt(self):
        self.assertEqual(self.invoke("run", "athena", " "), 2)
        self.config.write_text("invalid TOML", encoding="utf-8")
        self.assertEqual(self.invoke("run", "athena", "Review"), 2)
        self.config.unlink()
        self.assertEqual(self.invoke("run", "athena", "Review"), 2)

if __name__ == "__main__":
    unittest.main()
