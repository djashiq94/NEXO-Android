from __future__ import annotations

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MIGRATION = ROOT / "supabase/migrations/20261229120000_nexo_post_interaction_visibility_hardening.sql"
ASSERTIONS = ROOT / "ci/postgres/legacy_feed_privacy_assertions.sql"


def extract(source: str, name: str) -> tuple[str, str, str]:
    pattern = re.compile(
        rf"create\s+or\s+replace\s+function\s+public\.{re.escape(name)}\s*"
        rf"\(.*?\)\s*returns\s+(?P<result>.*?)\blanguage\b"
        rf"(?P<header>.*?)as\s+\$function\$(?P<body>.*?)\$function\$;",
        re.IGNORECASE | re.DOTALL,
    )
    matches = list(pattern.finditer(source))
    if len(matches) != 1:
        raise AssertionError(f"Expected exactly one {name} replacement; found {len(matches)}")
    match = matches[0]
    return match.group("result").lower(), ("language " + match.group("header")).lower(), match.group("body").lower()


class PostInteractionVisibilityMigrationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.sql = MIGRATION.read_text(encoding="utf-8")
        cls.lower = cls.sql.lower()
        cls.add_result, cls.add_header, cls.add_body = extract(cls.sql, "nexo_posts_add_comment")
        cls.react_result, cls.react_header, cls.react_body = extract(cls.sql, "nexo_posts_toggle_reaction")
        cls.assertions = ASSERTIONS.read_text(encoding="utf-8").lower()

    def test_preserves_existing_rpc_return_contracts(self) -> None:
        self.assertIn("uuid", self.add_result)
        self.assertIn("table(reacted boolean, reaction_count bigint)", self.react_result)

    def test_both_mutations_require_active_viewer(self) -> None:
        for body in (self.add_body, self.react_body):
            with self.subTest(body=body[:50]):
                self.assertIn("viewer_profile.account_status = 'active'", body)
                self.assertIn("active profile required", body)
                self.assertIn("using errcode = '42501'", body)

    def test_both_mutations_delegate_to_shared_post_visibility(self) -> None:
        self.assertIn("public.nexo_posts_can_view_post(p_post_id)", self.add_body)
        self.assertIn("public.nexo_posts_can_view_post(p_post_id)", self.react_body)

    def test_reaction_allowlist_and_toggle_semantics_are_preserved(self) -> None:
        for reaction in ("like", "love", "care", "haha", "wow", "sad", "angry"):
            self.assertIn(f"'{reaction}'", self.react_body)
        self.assertIn("delete from public.post_reactions", self.react_body)
        self.assertIn("update public.post_reactions", self.react_body)
        self.assertIn("insert into public.post_reactions", self.react_body)
        self.assertIn("pg_catalog.count(*)", self.react_body)

    def test_security_context_and_authenticated_acl_are_preserved(self) -> None:
        for header in (self.add_header, self.react_header):
            self.assertRegex(header, r"language\s+plpgsql")
            self.assertIn("security definer", header)
            self.assertIn("set search_path = ''", header)
        self.assertIn("revoke all on function public.nexo_posts_add_comment(uuid, text) from public, anon", self.lower)
        self.assertIn("revoke all on function public.nexo_posts_toggle_reaction(uuid, text) from public, anon", self.lower)
        self.assertIn("to authenticated, service_role", self.lower)
        self.assertIn("grant execute on function public.nexo_posts_add_comment(uuid, text) to authenticated, service_role", self.lower)
        self.assertIn("grant execute on function public.nexo_posts_toggle_reaction(uuid, text) to authenticated, service_role", self.lower)

    def test_migration_is_forward_only_and_does_not_change_tables(self) -> None:
        self.assertTrue(self.lower.lstrip().startswith("--"))
        self.assertIn("begin;", self.lower)
        self.assertIn("commit;", self.lower)
        for forbidden in ("drop function", "alter table", "create table", "drop table"):
            self.assertNotIn(forbidden, self.lower)

    def test_isolated_fixture_covers_lock_blocks_shared_source_and_inactive_viewer(self) -> None:
        for phrase in (
            "profile lock blocks comment creation",
            "mutual block blocks post reaction",
            "hidden shared source blocks comment creation",
            "inactive viewer denied post reaction",
            "post reaction creation contract changed",
        ):
            with self.subTest(phrase=phrase):
                self.assertIn(phrase, self.assertions)


if __name__ == "__main__":
    unittest.main(verbosity=2)
