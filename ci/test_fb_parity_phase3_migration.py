from __future__ import annotations

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PHASE3_SQL = ROOT / "supabase/migrations/20270101063054_nexo_fb_parity_phase3_groups_feed_events_pages.sql"
PHASE3_HARDENING_SQL = ROOT / "supabase/migrations/20270101133452_nexo_fb_parity_phase3_hardening.sql"


def extract_function_body(sql: str, function_name: str) -> str:
    pattern = re.compile(
        rf"create or replace function public\.{re.escape(function_name)}\(.*?\$function\$(.*?)\$function\$;",
        re.IGNORECASE | re.DOTALL,
    )
    match = pattern.search(sql)
    if not match:
        raise AssertionError(f"Function public.{function_name} not found")
    return match.group(1).lower()


class FbParityPhase3MigrationTests(unittest.TestCase):
    def test_all_phase3_tables_are_rls_locked_and_revoked(self):
        sql = PHASE3_SQL.read_text(encoding="utf-8").lower()
        for table in (
            "community_group_settings",
            "community_group_posts",
            "community_group_post_reactions",
            "community_group_post_comments",
            "events",
            "event_rsvps",
            "pages",
            "page_followers",
            "page_posts",
            "page_post_likes",
        ):
            self.assertIn(f"create table if not exists public.{table}", sql)
            self.assertIn(f"alter table public.{table} enable row level security", sql)
            self.assertIn(f"revoke all on table public.{table} from public, anon, authenticated", sql)

    def test_all_phase3_rpcs_are_hardened_and_privacy_aware(self):
        sql = PHASE3_SQL.read_text(encoding="utf-8").lower()
        for fn in (
            "nexo_group_feed_get_settings(",
            "nexo_group_feed_update_settings(",
            "nexo_group_feed_create_post(",
            "nexo_group_feed_list_posts(",
            "nexo_group_feed_moderate_post(",
            "nexo_group_feed_toggle_reaction(",
            "nexo_group_feed_add_comment(",
            "nexo_group_feed_list_comments(",
            "nexo_events_can_view(",
            "nexo_events_create(",
            "nexo_events_list(",
            "nexo_events_set_rsvp(",
            "nexo_events_cancel(",
            "nexo_pages_create(",
            "nexo_pages_list(",
            "nexo_pages_toggle_follow(",
            "nexo_pages_create_post(",
            "nexo_pages_list_posts(",
            "nexo_pages_toggle_post_like(",
            "nexo_pages_delete_post(",
        ):
            self.assertIn(f"create or replace function public.{fn}", sql)
        self.assertIn("set search_path = ''", sql)
        self.assertIn("allow_name_discovery", sql)
        self.assertIn("public.user_blocks", sql)
        self.assertIn("account_status = 'active'", sql)
        self.assertIn("escape '\\'", sql)

    def test_phase3_hardening_migration_enforces_per_function_security_invariants(self):
        sql = PHASE3_HARDENING_SQL.read_text(encoding="utf-8")

        comments_fn = extract_function_body(sql, "nexo_group_feed_list_comments")
        self.assertIn("gp.approval_status = 'approved'", comments_fn)
        self.assertIn("post_author.account_status = 'active'", comments_fn)
        self.assertIn("v_author_id", comments_fn)
        self.assertIn("public.user_blocks", comments_fn)

        moderate_fn = extract_function_body(sql, "nexo_group_feed_moderate_post")
        self.assertIn("group post unavailable", moderate_fn)
        self.assertIn("only approved posts can be pinned", moderate_fn)
        self.assertIn("approval_status = 'rejected', is_pinned = false", moderate_fn)

        for locked_fn in (
            "nexo_group_feed_toggle_reaction",
            "nexo_events_set_rsvp",
            "nexo_pages_create",
            "nexo_pages_toggle_follow",
            "nexo_pages_toggle_post_like",
        ):
            body = extract_function_body(sql, locked_fn)
            self.assertIn("pg_advisory_xact_lock", body, f"Missing advisory lock in {locked_fn}")

        events_list_fn = extract_function_body(sql, "nexo_events_list")
        self.assertNotIn("public.nexo_events_can_view(", events_list_fn)
        self.assertIn("public.friendships", events_list_fn)

        pages_list_fn = extract_function_body(sql, "nexo_pages_list")
        self.assertIn("pg_catalog.left(", pages_list_fn)


if __name__ == "__main__":
    unittest.main()
