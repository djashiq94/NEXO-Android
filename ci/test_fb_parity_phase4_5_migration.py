from __future__ import annotations

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PHASE4_5_SQL = ROOT / "supabase/migrations/20270101140242_nexo_fb_parity_phase4_5_memories_live_e2ee.sql"
LIVE_FN = ROOT / "supabase/functions/nexo-live-session/index.ts"


def extract_function_body(sql: str, function_name: str) -> str:
    pattern = re.compile(
        rf"create or replace function public\.{re.escape(function_name)}\(.*?\$function\$(.*?)\$function\$;",
        re.IGNORECASE | re.DOTALL,
    )
    match = pattern.search(sql)
    if not match:
        raise AssertionError(f"Function public.{function_name} not found")
    return match.group(1).lower()


class FbParityPhase45MigrationTests(unittest.TestCase):
    def test_all_phase4_5_tables_are_rls_locked_and_revoked(self):
        sql = PHASE4_5_SQL.read_text(encoding="utf-8").lower()
        for table in (
            "memory_hidden_items",
            "live_streams",
            "live_stream_comments",
            "e2ee_identity_keys",
            "e2ee_conversation_settings",
        ):
            self.assertIn(f"create table if not exists public.{table}", sql)
            self.assertIn(f"alter table public.{table} enable row level security", sql)
            self.assertIn(f"revoke all on table public.{table} from public, anon, authenticated", sql)

    def test_all_phase4_5_rpcs_enforce_security_and_privacy_invariants(self):
        sql = PHASE4_5_SQL.read_text(encoding="utf-8")
        for fn in (
            "nexo_memories_list",
            "nexo_memories_hide_item",
            "nexo_memories_unhide_item",
            "nexo_memories_share_to_feed",
            "nexo_live_list_streams",
            "nexo_live_list_comments",
            "nexo_live_add_comment",
            "nexo_live_send_reaction",
            "nexo_e2ee_publish_identity_key",
            "nexo_e2ee_get_conversation_state",
            "nexo_e2ee_set_conversation_enabled",
        ):
            body = extract_function_body(sql, fn)
            self.assertIn("auth.uid()", body, f"Missing auth.uid() in {fn}")
            self.assertIn("account_status = 'active'", body, f"Missing active profile check in {fn}")

        live_list = extract_function_body(sql, "nexo_live_list_streams")
        self.assertNotIn("provider_meeting_id", live_list)
        self.assertIn("allow_name_discovery", live_list)
        self.assertIn("public.user_blocks", live_list)

        e2ee_toggle = extract_function_body(sql, "nexo_e2ee_set_conversation_enabled")
        self.assertIn("pg_advisory_xact_lock", e2ee_toggle)
        self.assertIn("c.conversation_type = 'direct'", e2ee_toggle)
        self.assertIn("public.user_blocks", e2ee_toggle)

    def test_live_session_edge_function_uses_mfa_and_livestream_presets(self):
        src = LIVE_FN.read_text(encoding="utf-8")
        self.assertIn("getMfaGateFailure", src)
        self.assertIn("getActiveSessionFailure", src)
        self.assertIn("livestream_host", src)
        self.assertIn("livestream_viewer", src)


if __name__ == "__main__":
    unittest.main()
