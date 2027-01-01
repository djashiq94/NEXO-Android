from __future__ import annotations

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PHASE4_5_SQL = ROOT / "supabase/migrations/20270101140242_nexo_fb_parity_phase4_5_memories_live_e2ee.sql"
PHASE4_5_HARDENING_SQL = ROOT / "supabase/migrations/20270101142627_nexo_fb_parity_phase4_5_hardening.sql"
LIVE_FN = ROOT / "supabase/functions/nexo-live-session/index.ts"
TRANSLATE_FN = ROOT / "supabase/functions/nexo-message-translate/index.ts"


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

        hardening_sql = PHASE4_5_HARDENING_SQL.read_text(encoding="utf-8").lower()
        self.assertIn("create table if not exists public.live_stream_viewers", hardening_sql)
        self.assertIn("alter table public.live_stream_viewers enable row level security", hardening_sql)
        self.assertIn("revoke all on table public.live_stream_viewers from public, anon, authenticated", hardening_sql)
        self.assertIn("live_streams_one_live_per_host_idx", hardening_sql)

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

        hardening_sql = PHASE4_5_HARDENING_SQL.read_text(encoding="utf-8")
        e2ee_state = extract_function_body(hardening_sql, "nexo_e2ee_get_conversation_state")
        self.assertIn("public.user_restrictions", e2ee_state)
        self.assertIn("public.message_requests", e2ee_state)

        e2ee_toggle = extract_function_body(hardening_sql, "nexo_e2ee_set_conversation_enabled")
        self.assertIn("pg_advisory_xact_lock", e2ee_toggle)
        self.assertIn("c.conversation_type = 'direct'", e2ee_toggle)
        self.assertIn("public.user_blocks", e2ee_toggle)
        self.assertIn("public.user_restrictions", e2ee_toggle)
        self.assertIn("public.message_requests", e2ee_toggle)

        share_mem = extract_function_body(hardening_sql, "nexo_memories_share_to_feed")
        self.assertIn("v_orig_visibility = 'only_me'", share_mem)

        live_react = extract_function_body(hardening_sql, "nexo_live_send_reaction")
        self.assertIn("if not found then", live_react)

    def test_live_session_and_translate_edge_functions_enforce_security_gates(self):
        src = LIVE_FN.read_text(encoding="utf-8")
        self.assertIn("getMfaGateFailure", src)
        self.assertIn("getActiveSessionFailure", src)
        self.assertIn("livestream_host", src)
        self.assertIn("livestream_viewer", src)
        self.assertIn("blocksError", src)
        self.assertIn("allow_name_discovery", src)
        self.assertIn("nexo_live_record_viewer_join", src)
        self.assertIn("nexo_live_record_viewer_leave", src)
        self.assertNotIn("Missing server configuration: ${name}`)", src)

        translate_src = TRANSLATE_FN.read_text(encoding="utf-8")
        self.assertIn("nexo:e2ee:v1:", translate_src)


if __name__ == "__main__":
    unittest.main()
