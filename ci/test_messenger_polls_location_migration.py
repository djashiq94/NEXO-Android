from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
MIGRATION = ROOT / "supabase/migrations/20261229100000_nexo_messenger_polls_and_location.sql"
READ_HARDENING = ROOT / "supabase/migrations/20261229100300_nexo_messenger_poll_location_read_rpc_hardening.sql"
REALTIME = ROOT / "supabase/migrations/20261229123000_nexo_realtime_message_locations.sql"
BLOCK_HARDENING = ROOT / "supabase/migrations/20261229125000_nexo_messenger_poll_location_block_hardening.sql"
BROADCAST = ROOT / "supabase/migrations/20261229150000_nexo_messenger_poll_realtime_broadcast.sql"

class MessengerPollLocationMigrationContractTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.sql = MIGRATION.read_text(encoding="utf-8")
        cls.read_sql = READ_HARDENING.read_text(encoding="utf-8")
        cls.realtime_sql = REALTIME.read_text(encoding="utf-8")
        cls.block_sql = BLOCK_HARDENING.read_text(encoding="utf-8")
        cls.broadcast_sql = BROADCAST.read_text(encoding="utf-8")

    def test_message_types_and_tables_are_present(self):
        self.assertIn("'poll'", self.sql)
        self.assertIn("'location'", self.sql)
        for table in ("message_polls", "message_poll_options", "message_poll_votes", "message_locations"):
            self.assertIn(f"public.{table}", self.sql)

    def test_poll_creation_is_group_only_and_bounded(self):
        self.assertIn("c.conversation_type = 'group'", self.sql)
        self.assertIn("v_count < 2 OR v_count > 10", self.sql)
        self.assertIn("GROUP BY pg_catalog.lower(x)", self.sql)
        self.assertIn("p_closes_at <= now()", self.sql)
        self.assertIn("Only the poll creator or group admin can close this poll", self.sql)

    def test_poll_read_vote_close_are_visibility_gated(self):
        self.assertIn("public.nexo_messaging_can_view_message(m.id)", self.sql)
        self.assertIn("public.nexo_messaging_can_view_message(p_message_id)", self.sql)
        self.assertIn("REVOKE ALL ON FUNCTION public.nexo_messaging_get_poll(uuid) FROM PUBLIC, anon", self.read_sql)
        self.assertIn("REVOKE ALL ON FUNCTION public.nexo_messaging_vote_poll(uuid,uuid) FROM PUBLIC, anon", self.sql)
        self.assertIn("REVOKE ALL ON FUNCTION public.nexo_messaging_close_poll(uuid) FROM PUBLIC, anon", self.sql)

    def test_location_is_member_scoped_and_time_bounded(self):
        self.assertIn("v_ttl < 300 OR v_ttl > 86400", self.sql)
        self.assertIn("expires_at > now()", self.sql)
        self.assertIn("cm.left_at IS NULL", self.sql)
        self.assertIn("public.nexo_messaging_can_view_message(m.id)", self.read_sql)

    def test_block_boundary_is_explicit_for_poll_and_location_reads(self):
        self.assertIn("FROM public.user_blocks ub", self.block_sql)
        self.assertIn("Poll is unavailable", self.block_sql)
        self.assertIn("m.sender_id", self.block_sql)
        self.assertIn("ml.expires_at > pg_catalog.now()", self.block_sql)

    def test_client_table_privileges_are_revoked(self):
        self.assertIn("REVOKE ALL ON TABLE public.message_polls, public.message_poll_options, public.message_poll_votes FROM anon, authenticated", self.sql)
        self.assertIn("REVOKE ALL ON TABLE public.message_locations FROM anon, authenticated", self.sql)

    def test_poll_and_location_updates_use_private_member_scoped_broadcast(self):
        self.assertIn("realtime.send(", self.broadcast_sql)
        self.assertIn("'conversation-poll:' || v_conversation_id::text", self.broadcast_sql)
        self.assertIn("'messenger_poll_changed'", self.broadcast_sql)
        self.assertIn("'messenger_location_changed'", self.broadcast_sql)
        self.assertIn("private.nexo_messaging_is_active_conversation_member", self.broadcast_sql)
        self.assertIn("private.nexo_mfa_access_allowed()", self.broadcast_sql)
        self.assertNotIn("'user_id'", self.broadcast_sql)
        self.assertNotIn("'latitude'", self.broadcast_sql)
        self.assertNotIn("'longitude'", self.broadcast_sql)
        self.assertIn("DROP TRIGGER IF EXISTS nexo_messenger_poll_vote_broadcast", self.broadcast_sql)

    def test_realtime_scope_contains_only_required_poll_location_tables(self):
        for table in ("message_polls", "message_poll_options", "message_poll_votes"):
            self.assertIn(f"tablename = '{table}'", self.sql)
        self.assertIn("message_locations", self.realtime_sql)

if __name__ == "__main__":
    unittest.main()
