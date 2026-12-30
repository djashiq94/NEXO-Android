from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SETTINGS = ROOT / "app/src/main/java/com/nexo/community/SettingsScreen.kt"
CHECKUP = ROOT / "app/src/main/java/com/nexo/community/NexoPrivacyCheckupDialog.kt"


class SettingsPrivacyStructureTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.settings = SETTINGS.read_text(encoding="utf-8")
        cls.checkup = CHECKUP.read_text(encoding="utf-8")

    def test_settings_groups_follow_the_seven_group_order(self):
        groups = (
            "Your account",
            "Audience & Visibility",
            "Messages & Interactions",
            "Notifications",
            "Security",
            "Your information",
            "Privacy Checkup",
        )
        positions = [self.settings.index(f'SettingsGroupHeading("{group}")') for group in groups]
        self.assertEqual(positions, sorted(positions))
        self.assertEqual(len(set(positions)), 7)

    def test_existing_settings_remain_in_their_responsible_groups(self):
        expected = (
            "AppUpdateSection()",
            "onOpenAccountInformation",
            "showAccountSwitcherDialog = true",
            "onOpenPrivacySettings",
            "MessagingReadReceiptPrivacySection()",
            "NotificationPreferencesSection()",
            "SystemAnnouncementAdminSection()",
            "NexoMfaSettingsSection()",
            "NexoDeviceSecuritySection()",
            "AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS",
            "showCallDiagnostics = true",
            "onOpenTerms",
            "onOpenPrivacy",
            "showLogoutDialog = true",
        )
        for source in expected:
            with self.subTest(source=source):
                self.assertIn(source, self.settings)

    def test_guided_checkup_covers_four_privacy_areas(self):
        for title in (
            "Audience and visibility",
            "Discovery and interactions",
            "Account security",
            "Your information",
        ):
            with self.subTest(title=title):
                self.assertIn(title, self.checkup)
        self.assertIn("Step ${step + 1} of 4", self.checkup)
        self.assertIn("onOpenPrivacySettings()", self.checkup)

    def test_checkup_does_not_claim_unavailable_data_workflows(self):
        self.assertIn("Data export and account deactivation or deletion workflows are not available yet", self.checkup)
        self.assertIn("this checkup does not download or delete information", self.checkup)


if __name__ == "__main__":
    unittest.main()
