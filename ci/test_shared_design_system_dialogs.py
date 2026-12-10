from __future__ import annotations

import re
import unittest
from pathlib import Path


REPO_ROOT = Path(__file__).resolve().parents[1]
SOURCE_ROOT = REPO_ROOT / "app" / "src" / "main" / "java"
DESIGN_SYSTEM_PATH = (
    REPO_ROOT
    / "app"
    / "src"
    / "main"
    / "java"
    / "com"
    / "nexo"
    / "community"
    / "NexoDesignSystem.kt"
)
DIRECT_MATERIAL_DIALOG_CALL = re.compile(r"(?<![A-Za-z0-9_])AlertDialog\\s*\\(")


class SharedDesignSystemDialogTests(unittest.TestCase):
    def test_screen_sources_use_the_shared_nexo_alert_dialog(self):
        violations = []
        for source_path in sorted(SOURCE_ROOT.rglob("*.kt")):
            if source_path == DESIGN_SYSTEM_PATH:
                continue

            source = source_path.read_text(encoding="utf-8")
            for match in DIRECT_MATERIAL_DIALOG_CALL.finditer(source):
                line_number = source.count("\\n", 0, match.start()) + 1
                relative_path = source_path.relative_to(REPO_ROOT)
                violations.append(f"{relative_path}:{line_number}")

        self.assertEqual(
            [],
            violations,
            "Screen code must use NexoAlertDialog; direct Material AlertDialog "
            "delegation belongs only in NexoDesignSystem.kt.",
        )

    def test_shared_wrapper_is_the_single_material_alert_dialog_delegate(self):
        design_system = DESIGN_SYSTEM_PATH.read_text(encoding="utf-8")
        calls = DIRECT_MATERIAL_DIALOG_CALL.findall(design_system)
        self.assertEqual(1, len(calls))
        self.assertIn("fun NexoAlertDialog(", design_system)
        self.assertIn("heading()", design_system)


if __name__ == "__main__":
    unittest.main()
