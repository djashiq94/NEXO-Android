from __future__ import annotations

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CURSOR_MIGRATION = ROOT / "supabase/migrations/20261205123234_20261205171000_nexo_feed_cursor_ranking_snapshot.sql"
LEGACY_MIGRATION = ROOT / "supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql"
REPOSITORY = ROOT / "app/src/main/java/com/nexo/community/PostsRepository.kt"
SCREEN = ROOT / "app/src/main/java/com/nexo/community/LiveFeedScreen.kt"


def function_body(source: str, name: str) -> str:
    pattern = re.compile(
        rf"create\s+(?:or\s+replace\s+)?function\s+public\.{re.escape(name)}\s*"
        rf"\(.*?\).*?as\s+\$function\$(?P<body>.*?)\$function\$;",
        re.IGNORECASE | re.DOTALL,
    )
    matches = list(pattern.finditer(source))
    if len(matches) != 1:
        raise AssertionError(f"Expected exactly one definition for {name}; found {len(matches)}")
    return matches[0].group("body").lower()


class NewsFeedCursorContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.cursor_source = CURSOR_MIGRATION.read_text(encoding="utf-8")
        cls.cursor = function_body(cls.cursor_source, "nexo_posts_get_feed_cursor")
        cls.legacy_source = LEGACY_MIGRATION.read_text(encoding="utf-8").lower()
        cls.repository = REPOSITORY.read_text(encoding="utf-8")
        cls.screen = SCREEN.read_text(encoding="utf-8")

    def test_all_five_existing_scopes_are_preserved(self) -> None:
        self.assertIn("p_scope not in ('all','latest','friends','following','favorites')", self.cursor)

    def test_cursor_requires_active_viewer_and_shared_visibility_helper(self) -> None:
        self.assertIn("p.id = v_viewer_id and p.account_status = 'active'", self.cursor)
        self.assertIn("public.nexo_posts_can_view_post(p.id)", self.cursor)
        self.assertIn("public.nexo_posts_can_view_post(original.id)", self.cursor)

    def test_mutual_blocks_hidden_posts_and_snoozes_are_filtered(self) -> None:
        self.assertIn("b.blocker_id = v_viewer_id and b.blocked_id = p.author_id", self.cursor)
        self.assertIn("b.blocker_id = p.author_id and b.blocked_id = v_viewer_id", self.cursor)
        self.assertIn("hidden.action = 'hide'", self.cursor)
        self.assertIn("snooze.snoozed_until > pg_catalog.now()", self.cursor)

    def test_recommended_cursor_freezes_ranking_snapshot(self) -> None:
        self.assertIn("p_ranking_as_of timestamptz default null", self.cursor_source.lower())
        self.assertIn("p_ranking_as_of is null", self.cursor)
        self.assertIn("v_ranking_as_of timestamptz := coalesce(p_ranking_as_of, pg_catalog.now())", self.cursor)
        self.assertIn("v_ranking_as_of - c.candidate_created_at", self.cursor)
        self.assertIn("nc.ranking_as_of", self.cursor)

    def test_keyset_order_and_has_more_contract_are_present(self) -> None:
        self.assertIn("(r.candidate_created_at, r.candidate_post_id) < (p_after_created_at, p_after_post_id)", self.cursor)
        self.assertIn("(r.relevance_score, r.candidate_created_at, r.candidate_post_id)", self.cursor)
        self.assertIn("limit (p_limit + 1)", self.cursor)
        self.assertIn("pg_catalog.count(*) > p_limit as has_more", self.cursor)

    def test_legacy_replacement_checks_active_viewer_and_shared_visibility(self) -> None:
        self.assertIn("viewer_profile.account_status = 'active'", self.legacy_source)
        self.assertIn("public.nexo_posts_can_view_post(p.id)", self.legacy_source)

    def test_android_repository_uses_cursor_rpc_and_ranking_snapshot(self) -> None:
        self.assertIn('function = "nexo_posts_get_feed_cursor"', self.repository)
        self.assertIn("p_ranking_as_of", self.repository)
        self.assertIn("rankingAsOf", self.repository)
        self.assertIn("isValidFor(scope)", self.repository)

    def test_android_maps_ranking_snapshot_into_the_next_cursor(self) -> None:
        self.assertIn("fun NexoFeedCursorRow.toNextCursor(scope: String)", self.repository)
        self.assertIn('nextCursorRankedAt.takeIf { scope == "all" }', self.repository)
        self.assertIn("rows.firstOrNull()?.toNextCursor(scope)", self.repository)

    def test_home_retains_existing_feed_scope_labels(self) -> None:
        for label in ("For you", "Friends", "Following", "Latest", "Favorites"):
            with self.subTest(label=label):
                self.assertIn(label.lower(), self.screen.lower())

    def test_feed_retries_failed_initial_load_after_validated_network_returns(self) -> None:
        self.assertIn("ConnectivityManager.NetworkCallback", self.screen)
        self.assertIn("registerDefaultNetworkCallback(callback)", self.screen)
        self.assertIn("unregisterNetworkCallback(callback)", self.screen)
        self.assertIn("NetworkCapabilities.NET_CAPABILITY_VALIDATED", self.screen)
        self.assertIn("shouldRetryNexoSectionAfterReconnect", self.screen)
        self.assertIn("feedRequestToken > 0 && loading && posts.isEmpty()", self.screen)


if __name__ == "__main__":
    unittest.main(verbosity=2)
