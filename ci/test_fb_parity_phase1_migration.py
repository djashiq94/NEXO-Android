from __future__ import annotations

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PHASE0_SQL = ROOT / "supabase/migrations/20270101042802_nexo_phase0_fk_indexes_and_worker_cron_schedules.sql"
PHASE1_SQL = ROOT / "supabase/migrations/20270101043219_nexo_fb_parity_saved_items_and_global_search.sql"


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


if __name__ == "__main__":
    unittest.main()
