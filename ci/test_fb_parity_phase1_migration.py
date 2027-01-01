from __future__ import annotations

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PHASE0_SQL = ROOT / "supabase/migrations/20270101042802_nexo_phase0_fk_indexes_and_worker_cron_schedules.sql"
PHASE1_SQL = ROOT / "supabase/migrations/20270101043219_nexo_fb_parity_saved_items_and_global_search.sql"
HARDENING_SQL = ROOT / "supabase/migrations/20270101050501_nexo_fb_parity_search_saved_privacy_hardening.sql"


class FbParityPhase1MigrationTests(unittest.TestCase):
    def test_phase0_fk_indexes_and_cron_migration_exists(self):
        sql = PHASE0_SQL.read_text(encoding="utf-8").lower()
        self.assertIn("message_locations_created_by_idx", sql)
        self.assertIn("message_polls_created_by_idx", sql)
        self.assertIn("nexo-call-cleanup-worker-every-2m", sql)
        self.assertIn("nexo-message-expiry-worker-every-5m", sql)
        self.assertIn("nexo-stories-expiry-worker-every-15m", sql)

    def test_remaining_foreign_key_covering_indexes_present(self):
        sql = PHASE1_SQL.read_text(encoding="utf-8").lower()
        self.assertIn("post_custom_audience_owner_user_id_idx", sql)
        self.assertIn("story_custom_audience_owner_user_id_idx", sql)
        self.assertIn("post_tags_tagger_user_id_idx", sql)

    def test_saved_tables_are_rls_locked_and_direct_access_revoked(self):
        sql = PHASE1_SQL.read_text(encoding="utf-8").lower()
        for table in ("saved_collections", "saved_items"):
            self.assertIn(f"create table if not exists public.{table}", sql)
            self.assertIn(f"alter table public.{table} enable row level security", sql)
            self.assertIn(f"revoke all on table public.{table} from public, anon, authenticated", sql)

    def test_saved_search_and_post_meta_rpcs_are_hardened(self):
        sql = PHASE1_SQL.read_text(encoding="utf-8").lower()
        for fn in (
            "nexo_saved_create_collection(",
            "nexo_saved_list_collections(",
            "nexo_saved_delete_collection(",
            "nexo_saved_toggle_item(",
            "nexo_saved_list_items(",
            "nexo_global_search(",
            "nexo_posts_set_meta(",
            "nexo_posts_get_meta(",
        ):
            self.assertIn(f"create or replace function public.{fn}", sql)
        self.assertIn("set search_path = ''", sql)
        self.assertIn("public.nexo_posts_can_view_post(", sql)
        self.assertIn("public.user_blocks", sql)
        self.assertIn("account_status = 'active'", sql)

    def test_privacy_hardening_migration_fixes_pii_and_block_boundaries(self):
        sql = HARDENING_SQL.read_text(encoding="utf-8").lower()
        self.assertIn("left join public.profile_privacy author_priv", sql)
        self.assertIn("coalesce(author_priv.allow_name_discovery, false)", sql)
        self.assertIn("and c.conversation_type = 'channel'", sql)
        self.assertIn("b.blocked_id = bcs.created_by", sql)
        self.assertIn("publisher.member_role = 'admin'", sql)
        self.assertIn("public.nexo_saved_get_saved_item_ids(", sql)
        self.assertIn("coalesce(pg_catalog.cardinality(p_post_ids), 0) between 1 and 100", sql)
        self.assertIn("v_per_domain_cap", sql)
        self.assertIn("revoke all on function public.nexo_saved_get_saved_item_ids(text,uuid[]) from public, anon", sql)
        self.assertIn("grant execute on function public.nexo_saved_get_saved_item_ids(text,uuid[]) to authenticated", sql)


if __name__ == "__main__":
    unittest.main()
