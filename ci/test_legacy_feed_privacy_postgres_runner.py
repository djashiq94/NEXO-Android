from __future__ import annotations
import unittest
from pathlib import Path
from test_legacy_feed_privacy_postgres import ASSERTIONS,INTERACTIONS,extract_function,install_visibility_helpers,validate_database_url
VALID="postgresql://postgres:postgres@127.0.0.1:5432/nexo_legacy_feed_test"
class TargetGuardTests(unittest.TestCase):
 def test_loopback_target_allowed(self): validate_database_url(VALID)
 def test_production_ref_rejected(self):
  with self.assertRaises(SystemExit): validate_database_url(VALID+"?application_name=ruerfdxpbywfyqtgzopi")
 def test_remote_supabase_rejected(self):
  with self.assertRaises(SystemExit): validate_database_url("postgresql://postgres:x@db.example.supabase.co:5432/nexo_legacy_feed_test")
 def test_non_loopback_rejected(self):
  for host in ("10.0.0.2","localhost","::1","db.internal"):
   with self.subTest(host=host),self.assertRaises(SystemExit): validate_database_url(VALID.replace("127.0.0.1",host))
 def test_wrong_database_rejected(self):
  with self.assertRaises(SystemExit): validate_database_url(VALID.replace("nexo_legacy_feed_test","postgres"))
 def test_wrong_user_rejected(self):
  with self.assertRaises(SystemExit): validate_database_url(VALID.replace("postgres:postgres@","tester:x@"))
 def test_unapproved_ports_rejected(self):
  for port in (6543,19999,32768,54323):
   with self.subTest(port=port),self.assertRaises(SystemExit): validate_database_url(VALID.replace(":5432/",f":{port}/"))
 def test_query_fragment_rejected(self):
  for suffix in ("?sslmode=require","#production"):
   with self.subTest(suffix=suffix),self.assertRaises(SystemExit): validate_database_url(VALID+suffix)
 def test_malformed_authority_and_port_are_rejected(self):
  for value in (
   "postgresql://postgres:postgres@[::1/nexo_legacy_feed_test",
   "postgresql://postgres:postgres@127.0.0.1:invalid/nexo_legacy_feed_test",
  ):
   with self.subTest(value=value),self.assertRaises(SystemExit): validate_database_url(value)
class HelperSourceTests(unittest.TestCase):
 def test_assertions_fixture_is_available(self): self.assertTrue(ASSERTIONS.is_file())
 def test_post_interaction_migration_is_available(self): self.assertTrue(INTERACTIONS.is_file())
 def test_cursor_fixture_and_assertions_are_available(self):
  root=Path(__file__).resolve().parents[1]
  self.assertTrue((root/"ci/postgres/news_feed_cursor_fixture.sql").is_file())
  self.assertTrue((root/"ci/postgres/news_feed_cursor_assertions.sql").is_file())
 def test_cursor_assertions_cover_pagination_snapshot_and_privacy(self):
  root=Path(__file__).resolve().parents[1]
  sql=(root/"ci/postgres/news_feed_cursor_assertions.sql").read_text(encoding="utf-8").lower()
  for fragment in (
   "latest timestamp/id pagination and terminal page",
   "recommended priority ordering, keyset continuation, and ranking snapshot",
   "friends/following/favorites scope boundaries",
   "hidden/snoozed/profile-lock/block/shared-source privacy",
   "legacy/cursor visibility parity for the same two-viewer post matrix",
   "cursor validation rejects incomplete, cross-scope, and invalid requests",
  ):
   with self.subTest(fragment=fragment): self.assertIn(fragment,sql)
 def test_helper_extraction_and_profile_lock_patch(self):
  root=Path(__file__).resolve().parents[1]
  base=extract_function(root/"supabase/migrations/20261203164635_nexo_feed_reposts.sql","nexo_posts_can_view_post")
  lock=extract_function(root/"supabase/migrations/20261204070906_nexo_profile_lock_privacy_enforcement.sql","nexo_profile_lock_blocks_view")
  self.assertIn("public.user_blocks",base); self.assertIn("profile_locked",lock)
  installed=install_visibility_helpers().lower()
  self.assertIn("not public.nexo_profile_lock_blocks_view(p.author_id, auth.uid())",installed)
  self.assertIn("p.shared_post_id is null or public.nexo_posts_can_view_post(p.shared_post_id)",installed)

 def test_reverse_direction_block_is_asserted(self):
  sql=ASSERTIONS.read_text(encoding="utf-8").lower()
  self.assertIn("insert into public.user_blocks values(b,a)",sql)
  self.assertIn("reverse-direction block did not hide author",sql)
 def test_unlocked_public_post_and_profile_photo_privacy_are_asserted(self):
  sql=ASSERTIONS.read_text(encoding="utf-8").lower()
  self.assertIn("unlocked public post not visible to non-friend",sql)
  self.assertIn("friends-only profile photo exposed to non-friend",sql)
 def test_owner_can_view_own_only_me_post(self):
  sql=ASSERTIONS.read_text(encoding="utf-8").lower()
  self.assertIn("owner could not see own only-me post",sql)
 def test_inactive_viewer_is_rejected(self):
  sql=ASSERTIONS.read_text(encoding="utf-8").lower()
  self.assertIn("inactive viewer unexpectedly accessed the legacy feed",sql)
  self.assertIn("pass: inactive viewer denied",sql)
 def test_post_interaction_visibility_cases_are_asserted(self):
  sql=ASSERTIONS.read_text(encoding="utf-8").lower()
  for fragment in ("profile lock blocks comment creation","mutual block blocks post reaction","hidden shared source blocks comment creation","inactive viewer denied post reaction","post reaction creation contract changed"):
   with self.subTest(fragment=fragment): self.assertIn(fragment,sql)
 def test_profile_photo_visibility_has_positive_and_negative_cases(self):
  sql=ASSERTIONS.read_text(encoding="utf-8").lower()
  for fragment in (
   "friends-only profile photo exposed to non-friend",
   "friends profile photo hidden from friend",
   "public profile photo hidden from non-friend",
   "owner profile photo hidden from owner",
   "photo is distinct from 'https://local.invalid/b.png'",
  ):
   with self.subTest(fragment=fragment): self.assertIn(fragment,sql)
 def test_runtime_catalog_contract_is_asserted(self):
  sql=ASSERTIONS.read_text(encoding="utf-8").lower()
  for fragment in (
   "pg_catalog.pg_proc",
   "p.provolatile",
   "p.prosecdef",
   "search_path=\"\"",
   "p.pronargdefaults",
   "v_output_names",
   "v_output_types",
   "legacy feed eleven-column postgresql return contract changed",
  ):
   with self.subTest(fragment=fragment): self.assertIn(fragment,sql)

if __name__=="__main__": unittest.main(verbosity=2)
