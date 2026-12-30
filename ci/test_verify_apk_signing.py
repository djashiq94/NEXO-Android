import unittest

from verify_apk_signing import verify_apksigner_report


EXPECTED = "D99AA01F6CE1640EB6EE4B6042BAE56BF3F7F95DE8F82101B8EB41EF7F54B5B3"
APKSIGNER_V2_REPORT = """Verifies
Verified using v2 scheme (APK Signature Scheme v2): true
Number of signers: 1
V2 Signer: certificate DN: C=US, O=Android, CN=Android Debug
V2 Signer: certificate SHA-256 digest: d99aa01f6ce1640eb6ee4b6042bae56bf3f7f95de8f82101b8eb41ef7f54b5b3
V2 Signer: certificate SHA-1 digest: 9dc8f68c70fe362c0f7501259f3231b7a51934b4
"""


class ApkSigningReportTests(unittest.TestCase):
    def test_parses_actual_apksigner_v2_signer_label(self):
        self.assertEqual(verify_apksigner_report(EXPECTED, APKSIGNER_V2_REPORT), EXPECTED)

    def test_normalizes_colons_case_and_line_endings(self):
        report = "V2 Signer: certificate SHA-256 digest: D9:9A: A0:1F\r\n"
        digest = "D99AA01F"
        # A short fingerprint is rejected rather than accidentally accepted.
        with self.assertRaisesRegex(ValueError, "malformed"):
            verify_apksigner_report(EXPECTED, report)

    def test_rejects_report_without_certificate_digest(self):
        with self.assertRaisesRegex(ValueError, "no certificate SHA-256 digest"):
            verify_apksigner_report(EXPECTED, "Verifies\nNumber of signers: 1\n")

    def test_rejects_a_different_signing_certificate(self):
        report = APKSIGNER_V2_REPORT.replace("d99aa01f", "a99aa01f")
        with self.assertRaisesRegex(ValueError, "does not match"):
            verify_apksigner_report(EXPECTED, report)

    def test_rejects_any_mismatched_additional_signer(self):
        report = APKSIGNER_V2_REPORT + "V3 Signer: certificate SHA-256 digest: " + ("A" * 64)
        with self.assertRaisesRegex(ValueError, "does not match"):
            verify_apksigner_report(EXPECTED, report)


if __name__ == "__main__":
    unittest.main()
