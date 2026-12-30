#!/usr/bin/env python3
"""Run the legacy-feed privacy migration against loopback PostgreSQL only."""
from __future__ import annotations
import os,re,subprocess,sys,time
from pathlib import Path
from urllib.parse import unquote,urlsplit
ROOT=Path(__file__).resolve().parents[1]
database_env = "nexo_legacy_feed_test_database_url"
ENV_NAME="NEXO_LEGACY_FEED_TEST_DATABASE_URL"
PROD_REF="ruerfdxpbywfyqtgzopi"
FIXTURE=ROOT/"ci/postgres/legacy_feed_privacy_fixture.sql"
ASSERTIONS=ROOT/"ci/postgres/legacy_feed_privacy_assertions.sql"
CURSOR_FIXTURE=ROOT/"ci/postgres/news_feed_cursor_fixture.sql"
CURSOR_ASSERTIONS=ROOT/"ci/postgres/news_feed_cursor_assertions.sql"
TARGET=ROOT/"supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql"
INTERACTIONS=ROOT/"supabase/migrations/20261229120000_nexo_post_interaction_visibility_hardening.sql"
VISIBILITY=ROOT/"supabase/migrations/20261203164635_nexo_feed_reposts.sql"
LOCK=ROOT/"supabase/migrations/20261204070906_nexo_profile_lock_privacy_enforcement.sql"

def validate_database_url(value:str)->None:
 try:
  parsed=urlsplit(value)
  hostname=(parsed.hostname or "").lower()
  port=parsed.port
  database=unquote(parsed.path.lstrip("/"))
 except ValueError: raise SystemExit("Safety stop: malformed PostgreSQL URL.") from None
 if PROD_REF in value: raise SystemExit("Safety stop: production Supabase reference is forbidden.")
 if parsed.scheme not in {"postgres","postgresql"}: raise SystemExit("Safety stop: PostgreSQL URL required.")
 if hostname!="127.0.0.1": raise SystemExit("Safety stop: only IPv4 loopback is permitted.")
 if port not in {5432,54322} and not (port is not None and 20000<=port<=32767): raise SystemExit("Safety stop: unapproved local port.")
 if database!="nexo_legacy_feed_test": raise SystemExit("Safety stop: wrong disposable database name.")
 if parsed.username!="postgres" or parsed.query or parsed.fragment: raise SystemExit("Safety stop: unexpected connection options.")
 print("Safety guard: loopback PostgreSQL target validated.")

def extract_function(path:Path,name:str)->str:
 source=path.read_text(encoding="utf-8")
 pattern=re.compile(r"create\s+or\s+replace\s+function\s+public\."+re.escape(name)+r"\s*\(.*?\)\s*returns\s+boolean.*?as\s+\$\$(?P<body>.*?)\$\$;",re.I|re.S)
 found=list(pattern.finditer(source))
 if len(found)!=1: raise SystemExit(f"Expected one {name} definition in {path.name}; found {len(found)}.")
 return found[0].group(0)

def install_visibility_helpers()->str:
 base=extract_function(VISIBILITY,"nexo_posts_can_view_post")
 lock=extract_function(LOCK,"nexo_profile_lock_blocks_view")
 old="and author_profile.account_status = 'active' and auth.uid() is not null\n      and ("
 new=("and author_profile.account_status = 'active' and auth.uid() is not null\n"
      "      and not public.nexo_profile_lock_blocks_view(p.author_id, auth.uid())\n"
      "      and (")
 if base.count(old)!=1: raise SystemExit("Safety stop: profile-lock patch anchor mismatch.")
 return lock+"\n\n"+base.replace(old,new,1)

def run_psql(url:str,file:Path|None=None,sql:str|None=None)->None:
 cmd=["psql","-X","--no-psqlrc","--set=ON_ERROR_STOP=1","--dbname",url]
 if file is not None: cmd.extend(["--file",str(file)]); subprocess.run(cmd,cwd=ROOT,check=True)
 elif sql is not None: cmd.extend(["--file","-"]); subprocess.run(cmd,cwd=ROOT,input=sql,text=True,check=True)
 else: raise ValueError("provide SQL file or SQL text")

def main()->int:
 url=os.environ.get(ENV_NAME,"")
 if not url: raise SystemExit(f"Set {ENV_NAME} to a loopback-only disposable database URL.")
 validate_database_url(url)
 for path in (FIXTURE,ASSERTIONS,CURSOR_FIXTURE,CURSOR_ASSERTIONS,TARGET,INTERACTIONS,VISIBILITY,LOCK):
  if not path.is_file(): raise SystemExit(f"Required source missing: {path.relative_to(ROOT)}")
 ready=False
 for _ in range(30):
  result=subprocess.run(["psql","-X","--no-psqlrc","--set=ON_ERROR_STOP=1","--dbname",url,"--tuples-only","--no-align","--command","SELECT current_database()"],cwd=ROOT,text=True,stdout=subprocess.PIPE,stderr=subprocess.DEVNULL,check=False)
  if result.returncode==0 and result.stdout.strip()=="nexo_legacy_feed_test": ready=True; break
  time.sleep(1)
 if not ready: raise SystemExit("Disposable legacy-feed PostgreSQL database did not become ready.")
 print("1/5 Creating synthetic Supabase-shaped fixture...")
 run_psql(url,file=FIXTURE)
 print("2/5 Installing source-derived audience/block/profile-lock helpers...")
 run_psql(url,sql=install_visibility_helpers())
 print("3/7 Installing the mapped cursor RPC and synthetic preference tables...")
 run_psql(url,file=CURSOR_FIXTURE)
 print("4/7 Applying legacy-feed privacy candidate migration...")
 run_psql(url,file=TARGET)
 print("5/7 Applying post reaction/comment visibility correction...")
 run_psql(url,file=INTERACTIONS)
 print("6/7 Running legacy-feed and post-interaction privacy assertions...")
 run_psql(url,file=ASSERTIONS)
 print("7/7 Running cursor pagination, ranking-snapshot, and privacy assertions...")
 run_psql(url,file=CURSOR_ASSERTIONS)
 print("PASS: isolated legacy feed, cursor pagination, and post-interaction PostgreSQL integration completed.")
 print("Synthetic identities only; no remote Supabase, production credentials, or external services used.")
 return 0

if __name__=="__main__":
 try: raise SystemExit(main())
 except subprocess.CalledProcessError as exc:
  print(f"PostgreSQL integration failed (exit {exc.returncode}).",file=sys.stderr)
  raise SystemExit(exc.returncode)
