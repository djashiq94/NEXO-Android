from __future__ import annotations

import re
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
INTEGRATION_TEST = ROOT / "supabase" / "tests" / "social_messaging_integration_test.ts"
VISIBILITY_MIGRATION = ROOT / "supabase" / "migrations" / "20261203164635_nexo_feed_reposts.sql"
PROFILE_LOCK_MIGRATION = ROOT / "supabase" / "migrations" / "20261204070906_nexo_profile_lock_privacy_enforcement.sql"
MIGRATION = (
    ROOT
    / "supabase"
    / "migrations"
    / "20261221100000_nexo_legacy_feed_privacy_hardening.sql"
)


class LegacyFeedPrivacyMigrationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.sql = MIGRATION.read_text(encoding="utf-8")
        cls.lower = cls.sql.lower()
        pattern = re.compile(
            r"create\s+or\s+replace\s+function\s+public\.nexo_posts_get_feed\s*"
            r"\(.*?\)\s*returns\s+table\s*\((?P<returns>.*?)\)"
            r"(?P<header>.*?)as\s+\$function\$(?P<body>.*?)\$function\$;",
            re.IGNORECASE | re.DOTALL,
        )
        matches = list(pattern.finditer(cls.sql))
        if len(matches) != 1:
            raise AssertionError(
                "Expected exactly one replacement of public.nexo_posts_get_feed(integer, integer)."
            )
        cls.match = matches[0]
        cls.header = cls.match.group("header").lower()
        cls.body = cls.match.group("body").lower()
        cls.returns = cls.match.group("returns").lower()

    def test_preserves_legacy_eleven_column_return_contract(self) -> None:
        columns = [
            re.sub(r"\s+", " ", part.strip())
            for part in self.returns.split(",")
        ]
        self.assertEqual(
            columns,
            [
                "post_id uuid",
                "author_id uuid",
                "author_name text",
                "username text",
                "profile_photo_url text",
                "content text",
                "visibility text",
                "created_at timestamptz",
                "reaction_count bigint",
                "comment_count bigint",
                "viewer_reaction text",
            ],
        )

    def test_preserves_rpc_signature_and_default_pagination_behavior(self) -> None:
        signature = self.match.group(0).lower().split("returns table", 1)[0]
        self.assertIn("p_limit integer default 30", signature)
        self.assertIn("p_offset integer default 0", signature)
        self.assertIn("limit greatest(1, least(coalesce(p_limit, 30), 50))", self.body)
        self.assertIn("offset greatest(coalesce(p_offset, 0), 0)", self.body)

    def test_function_keeps_hardened_execution_context(self) -> None:
        self.assertIn("language plpgsql", self.header)
        self.assertIn("stable", self.header)
        self.assertIn("security definer", self.header)
        self.assertRegex(self.header, r"set\s+search_path\s*=\s*''")
        self.assertIn("v_viewer_id uuid := auth.uid()", self.match.group(0).lower())

    def test_active_viewer_is_required(self) -> None:
        self.assertIn("viewer_profile.account_status = 'active'", self.body)
        self.assertIn("active profile required", self.body)
        self.assertIn("using errcode = '42501'", self.body)

    def test_all_rows_use_the_shared_post_visibility_boundary(self) -> None:
        self.assertIn("public.nexo_posts_can_view_post(p.id)", self.body)
        self.assertIn("p.status = 'active'", self.body)
        self.assertIn("p.deleted_at is null", self.body)
        self.assertIn("pr.account_status = 'active'", self.body)
        self.assertNotRegex(
            self.body,
            r"or\s+p\.visibility\s*=\s*'public'",
            "The legacy RPC must not reimplement an incomplete audience predicate.",
        )

    def test_profile_discovery_fields_remain_privacy_filtered(self) -> None:
        self.assertIn("author_priv.allow_name_discovery", self.body)
        self.assertIn("author_priv.allow_username_discovery", self.body)
        self.assertIn("author_priv.profile_visibility = 'public'", self.body)
        self.assertIn("author_priv.profile_visibility = 'friends'", self.body)
        self.assertIn("else 'nexo member'", self.body)
        self.assertIn("else null::text", self.body)

    def test_reactions_comments_and_viewer_reaction_keep_existing_shape(self) -> None:
        self.assertIn("from public.post_reactions r", self.body)
        self.assertIn("from public.post_comments c", self.body)
        self.assertIn("c.status = 'active'", self.body)
        self.assertIn("r.user_id = v_viewer_id", self.body)

    def test_authenticated_execute_is_preserved_without_public_access(self) -> None:
        self.assertRegex(
            self.lower,
            r"revoke\s+all\s+on\s+function\s+public\.nexo_posts_get_feed\s*"
            r"\(integer\s*,\s*integer\)\s+from\s+public\s*,\s*anon\s*;",
        )
        self.assertRegex(
            self.lower,
            r"grant\s+execute\s+on\s+function\s+public\.nexo_posts_get_feed\s*"
            r"\(integer\s*,\s*integer\)\s+to\s+authenticated\s*,\s*service_role\s*;",
        )

    def test_shared_visibility_helper_enforces_audience_blocks_and_shared_originals(self) -> None:
        source = VISIBILITY_MIGRATION.read_text(encoding="utf-8").lower()
        match = re.search(
            r"create\s+or\s+replace\s+function\s+public\.nexo_posts_can_view_post\s*"
            r"\(.*?\).*?as\s+\$\$(?P<body>.*?)\$\$;",
            source,
            re.DOTALL,
        )
        self.assertIsNotNone(match, "The shared post-visibility helper must exist.")
        body = match.group("body")
        self.assertIn("public.user_blocks", body)
        self.assertIn("p.visibility = 'public'", body)
        self.assertIn("p.visibility = 'friends'", body)
        self.assertIn("p.visibility = 'followers'", body)
        self.assertIn("p.shared_post_id is null or public.nexo_posts_can_view_post(p.shared_post_id)", body)

    def test_profile_lock_migration_hardens_the_shared_visibility_helper(self) -> None:
        source = PROFILE_LOCK_MIGRATION.read_text(encoding="utf-8").lower()
        self.assertIn("pg_get_functiondef('public.nexo_posts_can_view_post(uuid)'::regprocedure)", source)
        self.assertIn("not public.nexo_profile_lock_blocks_view(p.author_id, auth.uid())", source)

    def test_two_account_integration_covers_locked_and_blocked_legacy_feed(self) -> None:
        integration = INTEGRATION_TEST.read_text(encoding="utf-8").lower()
        self.assertIn('rpc("nexo_posts_get_feed"', integration)
        self.assertIn("lockedlegacyfeed", integration)
        self.assertIn("blockedlegacyfeed", integration)
        self.assertIn("profile-locked member", integration)
        self.assertIn("after the author blocked the viewer", integration)
        self.assertIn("lockedcommentattempt", integration)
        self.assertIn("lockedreactionattempt", integration)
        self.assertIn("blockedcommentattempt", integration)
        self.assertIn("blockedreactionattempt", integration)

    def test_migration_is_forward_only_and_does_not_mutate_schema(self) -> None:
        self.assertTrue(self.lower.lstrip().startswith("--"))
        self.assertNotRegex(
            self.lower,
            r"\b(drop\s+function|alter\s+table|create\s+table|drop\s+table)\b",
        )
        self.assertEqual(self.lower.count("create or replace function public.nexo_posts_get_feed"), 1)
        self.assertIn("begin;", self.lower)
        self.assertIn("commit;", self.lower)


if __name__ == "__main__":
    unittest.main(verbosity=2)
