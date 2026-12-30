from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SOURCE = (ROOT / "supabase/functions/nexo-app-update-publisher/index.ts").read_text()
WORKFLOW = (ROOT / ".github/workflows/android-debug.yml").read_text()


class AppUpdatePublisherContractTests(unittest.TestCase):
    def test_publisher_accepts_one_universal_apk(self):
        self.assertIn('const APK_SUFFIX = "universal";', SOURCE)
        self.assertIn("function parseApk(value: unknown): ApkInput", SOURCE)
        self.assertIn("Universal APK exceeds the 49 MB publication limit.", SOURCE)
        self.assertNotIn("parseVariants", SOURCE)

    def test_workflow_builds_exactly_one_universal_apk(self):
        self.assertIn("assembleUniversalDebug", WORKFLOW)
        self.assertNotIn("assembleArm64V8aDebug assembleArmeabiV7aDebug", WORKFLOW)
        self.assertNotIn("assembleArmeabiV7aDebug assembleX86_64Debug", WORKFLOW)
        self.assertIn('app/build/outputs/apk/universal/debug/app-universal-debug.apk', WORKFLOW)
        self.assertIn("Publish universal APK to Supabase Storage", WORKFLOW)

    def test_release_contract_is_exactly_one_universal_apk(self):
        build_step = WORKFLOW.split("- name: Build exactly one universal APK", 1)[1].split("\\n      - name:", 1)[0]
        verify_step = WORKFLOW.split("- name: Verify universal APK artifact", 1)[1].split("\\n      - name:", 1)[0]
        self.assertIn("assembleUniversalDebug", build_step)
        self.assertNotIn("assembleArm64V8aDebug", build_step)
        self.assertNotIn("assembleArmeabiV7aDebug", build_step)
        self.assertNotIn("assembleX86_64Debug", build_step)
        self.assertNotIn("assembleX86Debug", build_step)
        self.assertIn("find app/build/outputs/apk -type f -name '*.apk'", verify_step)
        self.assertIn("${#APK_FILES[@]} != 1", verify_step)
        self.assertIn('app/build/outputs/apk/universal/debug/app-universal-debug.apk', verify_step)
        self.assertNotIn("actions/upload-artifact", WORKFLOW)
        self.assertNotIn("upload-artifact", WORKFLOW)
        for abi in ("arm64-v8a", "armeabi-v7a", "x86_64", "x86"):
            self.assertIn(abi, verify_step)

    def test_publication_requires_explicit_manual_dispatch(self):
        publish_step = WORKFLOW.split("- name: Publish universal APK to Supabase Storage", 1)[1].split("\n      - name:", 1)[0]
        self.assertIn("github.event_name == 'workflow_dispatch'", publish_step)
        self.assertIn("inputs.publish_release", publish_step)
        self.assertNotIn("github.event_name == 'push'", publish_step)
        self.assertNotIn("github.ref == 'refs/heads/main'", publish_step)

    def test_publication_is_gated_on_successful_universal_build(self):
        publish_step = WORKFLOW.split("- name: Publish universal APK to Supabase Storage", 1)[1].split("\n      - name:", 1)[0]
        self.assertIn("steps.build.outcome == 'success'", publish_step)
        self.assertIn("github.event_name == 'workflow_dispatch'", publish_step)
        self.assertIn("inputs.publish_release", publish_step)

    def test_universal_artifact_is_verified_before_publication(self):
        self.assertIn("- name: Fail if universal APK build failed", WORKFLOW)
        self.assertIn("steps.build.outcome == 'failure'", WORKFLOW)
        verify_step = WORKFLOW.split("- name: Verify universal APK artifact", 1)[1].split("\n      - name:", 1)[0]
        self.assertIn("apksigner", verify_step)
        self.assertIn("openssl x509 -noout -fingerprint -sha256", verify_step)
        self.assertIn('verify --verbose --print-certs "$APK" > apksigner-report.txt 2>&1', verify_step)
        self.assertIn('python3 ci/verify_apk_signing.py --expected "$EXPECTED_CERT" --report apksigner-report.txt', verify_step)
        self.assertNotIn("Signer #1 certificate SHA-256 digest", verify_step)
        self.assertIn("ci/test_verify_apk_signing.py", WORKFLOW)
        self.assertIn("Verify Gradle debug signing configuration", WORKFLOW)
        self.assertIn(":app:signingReport", WORKFLOW)
        self.assertIn("GRADLE_CERT", WORKFLOW)
        self.assertIn("dump badging", verify_step)
        self.assertIn("sha256sum", verify_step)
        self.assertIn("49000000", verify_step)
        for abi in ("arm64-v8a", "armeabi-v7a", "x86_64", "x86"):
            self.assertIn(abi, verify_step)
        self.assertLess(
            WORKFLOW.index("- name: Verify universal APK artifact"),
            WORKFLOW.index("- name: Publish universal APK to Supabase Storage"),
        )
        publish_step = WORKFLOW.split("- name: Publish universal APK to Supabase Storage", 1)[1].split("\n      - name:", 1)[0]
        self.assertIn("steps.verify_apk.outcome == 'success'", publish_step)

    def test_manifest_is_single_apk_and_legacy_updater_compatible(self):
        self.assertIn('apk_url: publicUrl(apkPath)', SOURCE)
        self.assertIn('"apk_variants" in confirmed', SOURCE)
        self.assertIn('"apk_variants" in manifest', SOURCE)
        self.assertNotIn("apk_variants:", SOURCE)

    def test_retention_keeps_four_latest_distinct_release_versions(self):
        self.assertIn("slice(0, 4)", SOURCE)
        self.assertIn("Retain every", SOURCE)
        self.assertIn('supabase.storage.from(BUCKET).remove(obsolete.slice(index, index + 100))', SOURCE)

    def test_cleanup_only_targets_known_nexo_apk_names(self):
        self.assertIn("arm64-v8a|armeabi-v7a|x86_64|x86|universal", SOURCE)
        self.assertIn("cleanupOldReleases", SOURCE)

    def test_manifest_readback_precedes_retention_cleanup(self):
        self.assertLess(SOURCE.index("Published universal APK manifest read-back failed"), SOURCE.index("const deleted = await cleanupOldReleases();"))


if __name__ == "__main__":
    unittest.main()
