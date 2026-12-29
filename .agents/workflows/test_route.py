"""Offline checks for workflow selection and project boundaries."""
import json
import tempfile
import unittest
from pathlib import Path

from route import route


class RouteTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.base = Path(self.temp.name)
        root = self.base / "project"
        (root / "nested").mkdir(parents=True)
        data = {"projects": [{"root": str(root), "active": True,
            "guides": [{"scope": ".", "source": "AGENTS.md", "path": "guide.md", "kind": "guide"},
                       {"scope": "nested", "source": "nested/AGENTS.md", "path": "nested.md", "kind": "guide"}],
            "skills": [{"name": "laravel-best-practices", "description": "Laravel conventions",
                        "scope": ".", "path": "skills/laravel"}]}]}
        (self.base / "projects.json").write_text(json.dumps(data))

    def tearDown(self):
        self.temp.cleanup()

    def test_overlapping_workflows(self):
        result = route(self.base / "project", "Implement Laravel UI and prepare a PR", self.base)
        self.assertTrue({"development", "design", "pull-requests"} <= {w["name"] for w in result["workflows"]})
        self.assertEqual(result["candidate_skills"][0]["name"], "laravel-best-practices")
        self.assertEqual(len(result["available_skills"]), 1)
        self.assertEqual(len(result["project_guidance"]), 1)

    def test_nested_scope(self):
        result = route(self.base / "project/nested", "Review code", self.base)
        self.assertEqual(len(result["project_guidance"]), 2)

    def test_unrelated_project(self):
        result = route(self.base / "elsewhere", "Review a poem", self.base)
        self.assertEqual(result["projects"], [])
        self.assertEqual(result["project_guidance"], [])
        self.assertIn("writing", [w["name"] for w in result["workflows"]])



    def test_local_guidance_preserves_vendor_configuration(self):
        root = self.base / "project"
        manifest = self.base / "projects.json"
        data = json.loads(manifest.read_text())
        project = data["projects"][0]
        project["guidance_mode"] = "local"
        project["guides"][0]["source"] = str(root / "AGENTS.md")
        project["skills"][0]["source"] = str(root / ".agents/skills/laravel/SKILL.md")
        project["skills"].append(project["skills"][0] | {"source": str(root / ".cursor/skills/laravel/SKILL.md")})
        manifest.write_text(json.dumps(data))
        result = route(root, "Implement Laravel", self.base)
        self.assertEqual(result["project_guidance"][0]["path"], str(root / "AGENTS.md"))
        self.assertEqual(result["available_skills"][0]["path"], str(root / ".agents/skills/laravel/SKILL.md"))
        self.assertEqual(len(result["available_skills"]), 1)


class SharedRouteTests(unittest.TestCase):
    def test_shared_skills_and_scoped_precedence(self):
        with tempfile.TemporaryDirectory() as folder:
            base = Path(folder)
            root = base / "project"
            (base / "projects.json").write_text(json.dumps({"projects": [{
                "root": str(root), "active": True, "guides": [], "skills": [{
                    "name": "ui-ux-pro-max", "path": "skills/local-ui", "description": "UI interface"
                }]
            }]}))
            (base / "shared-skills.json").write_text(json.dumps([
                {"name": "karpathy-guidelines", "path": "~/skills/karpathy/SKILL.md", "workflows": ["development"], "triggers": [], "required_for": ["development"]},
                {"name": "ui-ux-pro-max", "path": "~/skills/ui/SKILL.md", "workflows": ["design"], "triggers": ["UI"], "required_for": []}
            ]))
            result = route(root, "Implement Laravel UI", base)
            self.assertEqual({w["name"] for w in result["workflows"]}, {"general", "development", "design"})
            self.assertEqual([s["name"] for s in result["required_skills"]], ["karpathy-guidelines"])
            self.assertEqual(next(s["path"] for s in result["available_skills"] if s["name"] == "ui-ux-pro-max"), str(base / "skills/local-ui/SKILL.md"))
            other = route(base / "other", "Design a UI", base)
            self.assertEqual([s["name"] for s in other["candidate_skills"]], ["ui-ux-pro-max"])
            self.assertEqual(other["required_skills"], [])

    def test_common_words_do_not_select_unrelated_skills(self):
        with tempfile.TemporaryDirectory() as folder:
            base = Path(folder)
            root = base / "project"
            (base / "projects.json").write_text(json.dumps({"projects": [{
                "root": str(root), "active": True, "guides": [], "skills": [{
                    "name": "faber-ready", "path": "skills/faber", "description": "Assess a poem for submission"
                }]
            }]}))
            self.assertEqual(route(root, "Fix grammar in a poem", base)["candidate_skills"], [])
            manifest = base / "projects.json"
            data = json.loads(manifest.read_text())
            data["projects"][0]["skills"] = [{"name": "artemis-workflow", "path": "skills/artemis", "description": "Job search workflow"}]
            manifest.write_text(json.dumps(data))
            self.assertEqual(route(root, "Improve the workflow", base)["candidate_skills"], [])

    def test_document_conversion_selects_shared_skill(self):
        with tempfile.TemporaryDirectory() as folder:
            base = Path(folder)
            (base / "projects.json").write_text('{"projects": []}')
            (base / "shared-skills.json").write_text(json.dumps([{
                "name": "markitdown", "path": "~/skills/markitdown/SKILL.md",
                "workflows": ["conversion"], "triggers": ["convert"], "required_for": []
            }]))
            result = route(base, "Convert a PDF to Markdown", base)
            self.assertIn("conversion", [w["name"] for w in result["workflows"]])
            self.assertEqual([s["name"] for s in result["candidate_skills"]], ["markitdown"])

    def test_project_knowledge_uses_most_specific_root(self):
        with tempfile.TemporaryDirectory() as folder:
            base = Path(folder)
            root = base / "project"
            (base / "projects.json").write_text(json.dumps({"projects": [
                {"root": str(root), "active": True, "guides": [], "skills": [], "knowledge": {"record": "~/parent.md"}},
                {"root": str(root / "child"), "active": True, "guides": [], "skills": [], "knowledge": {"record": "~/child.md"}}
            ]}))
            self.assertEqual(route(root / "child", "Plan a project", base)["project_knowledge"]["record"], str(Path.home() / "child.md"))
            self.assertIsNone(route(base / "other", "Plan a project", base)["project_knowledge"])

    def test_noncode_and_other_workflows(self):
        with tempfile.TemporaryDirectory() as folder:
            base = Path(folder)
            (base / "projects.json").write_text('{"projects": []}')
            for task, expected in [("Fix grammar in a poem", {"writing"}), ("Implement a responsive UI", {"development", "design"}), ("Plan a project", {"planning"}),
                                   ("Review a job application", {"career"}), ("Improve the workflow", {"learning"}),
                                   ("Review security vulnerabilities", {"security"}), ("Prepare a pull request", {"development", "pull-requests"})]:
                result = route(base, task, base)
                self.assertEqual({w["name"] for w in result["workflows"]}, expected | {"general"}, task)


class LearningTests(unittest.TestCase):
    def test_redaction_and_deduplication(self):
        from learn import record
        with tempfile.TemporaryDirectory() as folder:
            state = Path(folder)
            first = record("writing", "example", "Keep examples short and concrete", state)
            self.assertFalse(first["requires_approval"])
            self.assertTrue(record("writing", "example", "Keep examples short and concrete", state)["duplicate"])
            with self.assertRaises(ValueError):
                record("writing", "standard", "Contact user@example.com", state)
            self.assertTrue(record("writing", "standard", "Change the approval standard", state)["requires_approval"])


if __name__ == "__main__":
    unittest.main()


class LocalManifestTests(unittest.TestCase):
    def test_local_manifest_and_relative_root(self):
        from route import load_manifest, resolve_root
        with tempfile.TemporaryDirectory() as folder:
            base = Path(folder) / ".agents" / "workflows"
            base.mkdir(parents=True)
            (base / "projects.json").write_text('{"projects": []}')
            (base / "projects.local.json").write_text('{"projects": ["local"]}')
            self.assertEqual(load_manifest(base)["projects"], ["local"])
            self.assertEqual(resolve_root(".", base), Path(folder).resolve())
