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
        self.assertIn("All four ABI APKs published to Supabase Storage. Universal bootstrap published for legacy updater compatibility.", WORKFLOW)

    def test_publisher_retains_four_apks_for_two_latest_releases(self):
        self.assertIn("universal bootstrap", SOURCE)
        self.assertIn("Retain exactly four supported ABI files for each of the two newest", SOURCE)
        self.assertIn(".slice(0, 2)", SOURCE)
        self.assertIn("supabase.storage.from(BUCKET).remove(batch)", SOURCE)
        self.assertIn("Published NEXO manifest read-back failed; previous APK releases were retained.", SOURCE)

    def test_cleanup_only_targets_known_nexo_apk_names(self):
        self.assertIn("arm64-v8a|armeabi-v7a|x86_64|x86|universal", SOURCE)
        self.assertIn("file.abi === \"universal\"", SOURCE)


    def test_release_publication_requires_explicit_workflow_dispatch_approval(self):
        marker = "- name: Publish four-ABI APKs to Supabase Storage"
        if marker not in WORKFLOW:
            marker = "- name: Publish four ABI APKs to Supabase Storage"
        self.assertIn(marker, WORKFLOW)
        publish_step = WORKFLOW.split(marker, 1)[1].split("\n      - name:", 1)[0]
        self.assertIn("github.event_name == 'workflow_dispatch'", publish_step)
        self.assertIn("inputs.publish_release", publish_step)
        self.assertNotIn("github.event_name == 'push'", publish_step)


if __name__ == "__main__":
    unittest.main()
