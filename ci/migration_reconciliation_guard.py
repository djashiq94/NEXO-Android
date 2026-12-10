from __future__ import annotations

import csv
import re
import sys
from pathlib import Path

MIGRATION_FILENAME = re.compile(
    r"^(?P<version>[0-9]{14})_(?P<name>[a-z0-9][a-z0-9_]*)\.sql$"
)
LIVE_VERSION = re.compile(r"^[0-9]{14}$")
LIVE_NAME = re.compile(r"^[a-z0-9][a-z0-9_]*$")
CSV_HEADERS = (
    "local_file",
    "live_version",
    "live_name",
    "version_and_name_exact",
    "notes",
)


def validate_inventory(repo_root: Path | str) -> dict[str, int]:
    """Validate the checked-in migration report against tracked SQL filenames.

    This is a static repository consistency check. It does not connect to Supabase
    and cannot prove that a migration was applied or recover historical SQL.
    """
    root = Path(repo_root)
    migrations_dir = root / "supabase" / "migrations"
    csv_path = root / "docs" / "MIGRATION_RECONCILIATION.csv"

    if not migrations_dir.is_dir():
        raise ValueError(f"migration directory not found: {migrations_dir}")
    if not csv_path.is_file():
        raise ValueError(f"migration reconciliation CSV not found: {csv_path}")

    migration_files = sorted(
        path.name for path in migrations_dir.glob("*.sql") if path.is_file()
    )
    if not migration_files:
        raise ValueError(f"no top-level SQL migration files found: {migrations_dir}")

    errors: list[str] = []
    parsed_files: dict[str, re.Match[str]] = {}
    seen_filename_versions: dict[str, str] = {}
    for filename in migration_files:
        match = MIGRATION_FILENAME.fullmatch(filename)
        if match is None:
            errors.append(
                f"tracked migration filename is malformed: {filename!r}"
            )
        else:
            parsed_files[filename] = match
            filename_version = match.group("version")
            previous_file = seen_filename_versions.get(filename_version)
            if previous_file is not None:
                errors.append(
                    f"duplicate migration filename prefix {filename_version}: "
                    f"{previous_file!r} and {filename!r}"
                )
            else:
                seen_filename_versions[filename_version] = filename

    try:
        with csv_path.open("r", encoding="utf-8-sig", newline="") as handle:
            reader = csv.DictReader(handle)
            if tuple(reader.fieldnames or ()) != CSV_HEADERS:
                raise ValueError(
                    "CSV header must be exactly: " + ", ".join(CSV_HEADERS)
                )
            rows = list(reader)
    except (OSError, csv.Error) as exc:
        raise ValueError(
            f"could not read migration reconciliation CSV: {exc}"
        ) from exc

    seen_local_files: set[str] = set()
    seen_live_versions: set[str] = set()
    mapped = exact = mismatched = unmapped = live_only = 0

    for row_number, row in enumerate(rows, start=2):
        if None in row:
            errors.append(f"CSV row {row_number} has extra columns")
            continue
        if any(row.get(column) is None for column in CSV_HEADERS):
            errors.append(f"CSV row {row_number} has missing columns")
            continue

        local_file = (row["local_file"] or "").strip()
        live_version = (row["live_version"] or "").strip()
        live_name = (row["live_name"] or "").strip()
        exact_flag = (row["version_and_name_exact"] or "").strip().lower()

        if exact_flag not in {"yes", "no"}:
            errors.append(
                f"CSV row {row_number} must use yes/no for version_and_name_exact"
            )

        if bool(live_version) != bool(live_name):
            errors.append(
                f"CSV row {row_number} must provide both live_version and live_name, or neither"
            )

        if live_version:
            if LIVE_VERSION.fullmatch(live_version) is None:
                errors.append(
                    f"CSV row {row_number} has malformed live_version {live_version!r}"
                )
            elif live_version in seen_live_versions:
                errors.append(
                    f"CSV row {row_number} repeats live migration version {live_version}"
                )
            else:
                seen_live_versions.add(live_version)

            if LIVE_NAME.fullmatch(live_name) is None:
                errors.append(
                    f"CSV row {row_number} has malformed live_name {live_name!r}"
                )

        if local_file:
            if local_file in seen_local_files:
                errors.append(
                    f"CSV row {row_number} repeats local_file {local_file!r}"
                )
            seen_local_files.add(local_file)

            local_match = parsed_files.get(local_file)
            if local_match is None:
                if local_file not in migration_files:
                    errors.append(
                        f"CSV row {row_number} references an untracked SQL file {local_file!r}"
                    )
                continue

            if live_version and live_name:
                mapped += 1
                should_be_exact = (
                    local_match.group("version") == live_version
                    and local_match.group("name") == live_name
                )
                expected_flag = "yes" if should_be_exact else "no"
                if not should_be_exact:
                    errors.append(
                        f"tracked migration filename {local_file!r} does not match "
                        f"live ledger identity {live_version}_{live_name}.sql"
                    )
                if exact_flag != expected_flag:
                    errors.append(
                        f"CSV row {row_number} marks {local_file!r} as {exact_flag!r}; expected {expected_flag!r}"
                    )
                if should_be_exact:
                    exact += 1
                else:
                    mismatched += 1
            else:
                unmapped += 1
                if exact_flag != "no":
                    errors.append(
                        f"CSV row {row_number} for unmapped file {local_file!r} must be marked no"
                    )
        else:
            live_only += 1
            if not live_version or not live_name:
                errors.append(
                    f"CSV row {row_number} has no local_file and must identify a live-only migration"
                )
            if exact_flag != "no":
                errors.append(
                    f"CSV row {row_number} for a live-only migration must be marked no"
                )

    missing = sorted(set(migration_files) - seen_local_files)
    if missing:
        errors.append(
            "tracked migration files missing from CSV: " + ", ".join(missing)
        )

    unexpected = sorted(seen_local_files - set(migration_files))
    if unexpected:
        errors.append(
            "CSV local_file entries not present in the migration directory: "
            + ", ".join(unexpected)
        )

    if errors:
        raise ValueError(
            "Migration reconciliation inventory validation failed:\n- "
            + "\n- ".join(errors)
        )

    return {
        "tracked_files": len(migration_files),
        "csv_file_rows": len(seen_local_files),
        "mapped": mapped,
        "exact": exact,
        "version_name_mismatches": mismatched,
        "unmapped_tracked": unmapped,
        "live_only_rows": live_only,
    }


def main() -> int:
    repo_root = Path(__file__).resolve().parents[1]
    try:
        summary = validate_inventory(repo_root)
    except ValueError as exc:
        print(str(exc), file=sys.stderr)
        return 1

    print(
        "Migration reconciliation inventory guard passed "
        "(static CSV/file consistency only)."
    )
    print(
        "Tracked SQL files: {tracked_files}; CSV file rows: {csv_file_rows}; "
        "mapped: {mapped}; exact: {exact}; version/name mismatches: "
        "{version_name_mismatches}; unmapped tracked: {unmapped_tracked}; "
        "live-only rows: {live_only_rows}.".format(**summary)
    )
    print("This guard does not query Supabase or resolve migration history.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
