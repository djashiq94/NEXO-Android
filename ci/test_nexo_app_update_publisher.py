from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SOURCE = (ROOT / "supabase/functions/nexo-app-update-publisher/index.ts").read_text()
WORKFLOW = (ROOT / ".github/workflows/android-debug.yml").read_text()


class AppUpdatePublisherContractTests(unittest.TestCase):
    def test_signed_upload_urls_are_normalized(self):
        self.assertIn("function absoluteSignedUrl(value: string): string", SOURCE)
        self.assertIn("apk_upload_url: absoluteSignedUrl(data.signedUrl)", SOURCE)
        self.assertNotIn('`\u0024{SUPABASE_URL}\u0024{data.signedUrl}`', SOURCE)

    def test_publisher_accepts_exact_four_abis(self):
        self.assertIn('const ALLOWED_ABIS = ["arm64-v8a", "armeabi-v7a", "x86_64", "x86"] as const;', SOURCE)
        self.assertIn("value.length !== ALLOWED_ABIS.length", SOURCE)
        self.assertIn("Exactly four ABI-specific APK variants are required.", SOURCE)

    def test_workflow_builds_and_uploads_all_four_abis(self):
        for task in (
            "assembleArm64V8aDebug",
            "assembleArmeabiV7aDebug",
            "assembleX86_64Debug",
            "assembleX86Debug",
        ):
            self.assertIn(task, WORKFLOW)
        self.assertIn('response.get("uploads", [])', WORKFLOW)
        self.assertIn("All four ABI APKs published to Supabase Storage.", WORKFLOW)

    def test_publisher_never_deletes_existing_apk_artifacts(self):
        self.assertIn("Preserve all existing APK/update artifacts. No automatic deletion is allowed.", SOURCE)
        self.assertNotIn("storage.from(BUCKET).remove(", SOURCE)


if __name__ == "__main__":
    unittest.main()
