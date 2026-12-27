from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MIGRATION = ROOT / "supabase" / "migrations" / "20261227112000_nexo_post_attachment_thumbnail_metadata.sql"


def main() -> None:
    sql = MIGRATION.read_text(encoding="utf-8").lower()

    required = [
        "add column if not exists thumbnail_storage_bucket text",
        "add column if not exists thumbnail_storage_path text",
        "add column if not exists thumbnail_mime_type text",
        "add column if not exists thumbnail_file_size_bytes bigint",
        "add column if not exists thumbnail_width integer",
        "add column if not exists thumbnail_height integer",
        "post_attachments_thumbnail_metadata_consistency",
        "thumbnail_storage_bucket = 'nexo-post-media'",
        "thumbnail_mime_type in ('image/jpeg','image/png','image/webp')",
        "thumbnail_file_size_bytes between 1 and 5242880",
        "thumbnail_width between 1 and 4096",
        "thumbnail_height between 1 and 4096",
        "post_attachments_thumbnail_storage_path_unique",
    ]
    for token in required:
        assert token in sql, f"missing required thumbnail contract token: {token}"

    forbidden = [
        "drop table",
        "drop column",
        "truncate",
        "delete from",
        "alter table public.post_attachments enable row level security",
        "alter table public.post_attachments disable row level security",
        "create policy",
        "drop policy",
        "insert into storage.buckets",
        "delete from storage.objects",
        "update storage.objects",
    ]
    for token in forbidden:
        assert token not in sql, f"thumbnail draft contains forbidden/destructive operation: {token}"

    assert "begin;" in sql and "commit;" in sql
    assert "if not exists (" in sql
    print("Post attachment thumbnail metadata contract guard passed.")


if __name__ == "__main__":
    main()
