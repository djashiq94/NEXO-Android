#!/usr/bin/env python3
"""Compare Supabase CLI-fetched migration SQL with tracked sources lexically.

This is deliberately not a PostgreSQL parser and does not prove replayability.
It ignores whitespace and ordinary comments, normalizes unquoted identifier
case, preserves SQL strings and quoted identifiers, and lexes dollar-quoted
function/DO code bodies so formatting is ignored without discarding executable
tokens. Other dollar-quoted literals remain exact. PostgreSQL operators and
optimizer hints are preserved, and at most one duplicated final semicolon is
removed from the CLI-reconstructed file. The pg-delta transaction directive
is compared separately because it is a comment rather than SQL syntax.
"""

from __future__ import annotations

import argparse
import csv
import json
import re
import sys
from pathlib import Path
from typing import Any


Token = tuple[str, str]
DOLLAR_QUOTE_RE = re.compile(r"\$(?:[A-Za-z_][A-Za-z0-9_]*)?\$")
NUMBER_RE = re.compile(r"(?:[0-9]+(?:\.[0-9]*)?|\.[0-9]+)(?:[eE][+-]?[0-9]+)?")
OPERATOR_CHARS = set("~!@#%^&|?+-*/<>=:" + chr(96))
TRANSACTION_DIRECTIVE_RE = re.compile(
    r"(?:--|/\*)\s*pg-delta\s*:\s*transaction\s*=\s*(true|false)\b\s*(?:\*/)?",
    re.IGNORECASE,
)


def _identifier_start(char: str) -> bool:
    return char == "_" or char.isalpha() or ord(char) >= 128


def _identifier_part(char: str) -> bool:
    return _identifier_start(char) or char.isdigit() or char == "$"


def _scan_quoted(
    sql: str,
    start: int,
    quote: str,
    *,
    backslash_escapes: bool = False,
) -> int:
    """Return the offset after a quoted string/identifier, honoring doubled quotes."""
    index = start + 1
    while index < len(sql):
        char = sql[index]
        if char == quote:
            if index + 1 < len(sql) and sql[index + 1] == quote:
                index += 2
                continue
            return index + 1
        if char == "\\" and backslash_escapes:
            index += 2
        else:
            index += 1
    raise ValueError(f"unterminated {quote!r}-quoted token at character {start}")


def _scan_block_comment(sql: str, start: int) -> int:
    """PostgreSQL block comments can be nested."""
    depth = 1
    index = start + 2
    while index < len(sql):
        if sql.startswith("/*", index):
            depth += 1
            index += 2
        elif sql.startswith("*/", index):
            depth -= 1
            index += 2
            if depth == 0:
                return index
        else:
            index += 1
    raise ValueError(f"unterminated block comment at character {start}")


def lex_sql(sql: str) -> list[Token]:
    """Tokenize enough PostgreSQL lexical structure for conservative comparison."""
    tokens: list[Token] = []
    index = 0
    length = len(sql)

    while index < length:
        char = sql[index]

        if char.isspace():
            index += 1
            continue

        if sql.startswith("--", index):
            newline = sql.find("\n", index + 2)
            index = length if newline < 0 else newline + 1
            continue

        if sql.startswith("/*", index):
            end = _scan_block_comment(sql, index)
            raw = sql[index:end]
            # PostgreSQL planner hints are intentionally significant.
            if raw.startswith("/*+"):
                tokens.append(("hint", raw))
            index = end
            continue

        # Escape strings use backslash escapes; U& strings/identifiers retain
        # their prefix and complete raw spelling as one literal token.
        if (
            char in "eE"
            and index + 1 < length
            and sql[index + 1] == "'"
            and (index == 0 or not _identifier_part(sql[index - 1]))
        ):
            end = _scan_quoted(sql, index + 1, "'", backslash_escapes=True)
            tokens.append(("string", sql[index:end]))
            index = end
            continue

        if (
            sql[index : index + 2].lower() == "u&"
            and index + 2 < length
            and sql[index + 2] in {"'", '"'}
            and (index == 0 or not _identifier_part(sql[index - 1]))
        ):
            quote = sql[index + 2]
            end = _scan_quoted(
                sql,
                index + 2,
                quote,
                backslash_escapes=(quote == "'"),
            )
            kind = "string" if quote == "'" else "quoted_identifier"
            tokens.append((kind, sql[index:end]))
            index = end
            continue

        if char == "'":
            end = _scan_quoted(sql, index, "'")
            tokens.append(("string", sql[index:end]))
            index = end
            continue

        if char == '"':
            end = _scan_quoted(sql, index, '"')
            tokens.append(("quoted_identifier", sql[index:end]))
            index = end
            continue

        if char == "$":
            match = DOLLAR_QUOTE_RE.match(sql, index)
            if match:
                delimiter = match.group(0)
                body_start = match.end()
                body_end = sql.find(delimiter, body_start)
                if body_end < 0:
                    raise ValueError(
                        f"unterminated dollar-quoted body {delimiter!r} at character {index}"
                    )
                end = body_end + len(delimiter)
                body = sql[body_start:body_end]

                # A dollar quote after CREATE FUNCTION/PROCEDURE's AS clause,
                # or a DO command, contains executable SQL/PLpgSQL rather than
                # an opaque string literal. Tokenize that code so formatting
                # and ordinary comments do not create false migration diffs.
                # Keep all string literals, quoted identifiers, operators, and
                # planner hints inside the body under the normal strict rules.
                is_code_body = bool(tokens) and tokens[-1] == ("word", "as")

                # PostgreSQL DO defaults to PL/pgSQL when LANGUAGE is omitted.
                # Canonicalize that default so both legal spellings compare
                # equally, while a different explicit language remains visible.
                is_do_without_language = bool(tokens) and tokens[-1] == ("word", "do")
                is_do_with_language = (
                    len(tokens) >= 3
                    and tokens[-3] == ("word", "do")
                    and tokens[-2] == ("word", "language")
                    and tokens[-1][0] == "word"
                )
                if is_do_without_language:
                    tokens.extend([("word", "language"), ("word", "plpgsql")])
                if is_do_without_language or is_do_with_language:
                    is_code_body = True

                if is_code_body:
                    body_tokens = lex_sql(body)
                    tokens.append((
                        "dollar_code_body",
                        json.dumps(body_tokens, ensure_ascii=False, separators=(",", ":")),
                    ))
                else:
                    # Dollar quotes in expressions and dynamic SQL remain
                    # string literals, so their contents must compare exactly.
                    tokens.append(("dollar_body", sql[index:end]))
                index = end
                continue

        number = NUMBER_RE.match(sql, index)
        if number:
            raw = number.group(0)
            tokens.append(("number", raw))
            index = number.end()
            continue

        if _identifier_start(char):
            end = index + 1
            while end < length and _identifier_part(sql[end]):
                end += 1
            tokens.append(("word", sql[index:end].lower()))
            index = end
            continue

        if char in OPERATOR_CHARS:
            end = index + 1
            while end < length and sql[end] in OPERATOR_CHARS:
                # Do not consume the opening characters of a comment as an operator.
                if sql.startswith("--", end) or sql.startswith("/*", end):
                    break
                end += 1
            tokens.append(("operator", sql[index:end]))
            index = end
            continue

        if char in "()[],.;{}":
            tokens.append(("punctuation", char))
            index += 1
            continue

        # Preserve any uncommon punctuation rather than silently discarding it.
        tokens.append(("character", char))
        index += 1

    return tokens


def transaction_directives(sql: str) -> list[str]:
    """Extract directives only from actual SQL comments, never from literals/bodies."""
    directives: list[str] = []
    index = 0
    length = len(sql)
    while index < length:
        if sql.startswith("--", index):
            newline = sql.find("\n", index + 2)
            end = length if newline < 0 else newline
            comment = sql[index:end]
            directives.extend(
                value.lower() for value in TRANSACTION_DIRECTIVE_RE.findall(comment)
            )
            index = length if newline < 0 else newline + 1
            continue

        if sql.startswith("/*", index):
            end = _scan_block_comment(sql, index)
            comment = sql[index:end]
            directives.extend(
                value.lower() for value in TRANSACTION_DIRECTIVE_RE.findall(comment)
            )
            index = end
            continue

        char = sql[index]
        if (
            char in "eE"
            and index + 1 < length
            and sql[index + 1] == "'"
            and (index == 0 or not _identifier_part(sql[index - 1]))
        ):
            index = _scan_quoted(sql, index + 1, "'", backslash_escapes=True)
            continue

        if (
            sql[index : index + 2].lower() == "u&"
            and index + 2 < length
            and sql[index + 2] in {"'", '"'}
            and (index == 0 or not _identifier_part(sql[index - 1]))
        ):
            quote = sql[index + 2]
            index = _scan_quoted(
                sql,
                index + 2,
                quote,
                backslash_escapes=(quote == "'"),
            )
            continue

        if char in {"'", '"'}:
            index = _scan_quoted(sql, index, char)
            continue

        if char == "$" and (index == 0 or not _identifier_part(sql[index - 1])):
            match = DOLLAR_QUOTE_RE.match(sql, index)
            if match:
                delimiter = match.group(0)
                body_start = match.end()
                body_end = sql.find(delimiter, body_start)
                if body_end < 0:
                    raise ValueError(
                        f"unterminated dollar-quoted body {delimiter!r} at character {index}"
                    )
                index = body_end + len(delimiter)
                continue

        index += 1

    return directives


def remove_one_duplicate_terminal_semicolon(tokens: list[Token]) -> tuple[list[Token], bool]:
    """Remove exactly one extra final semicolon from CLI reconstruction, if present."""
    semicolon = ("punctuation", ";")
    if len(tokens) >= 2 and tokens[-1] == semicolon and tokens[-2] == semicolon:
        return tokens[:-1], True
    return tokens, False


def _first_difference(
    left: list[Token],
    right: list[Token],
) -> tuple[int, Token | None, Token | None] | None:
    for index, (left_token, right_token) in enumerate(zip(left, right)):
        if left_token != right_token:
            return index, left_token, right_token
    if len(left) != len(right):
        index = min(len(left), len(right))
        left_token = left[index] if index < len(left) else None
        right_token = right[index] if index < len(right) else None
        return index, left_token, right_token
    return None


def compare_sql_content(local_sql: str, fetched_sql: str) -> dict[str, Any]:
    """Compare one tracked migration with its CLI-fetched representation."""
    local_tokens = lex_sql(local_sql)
    fetched_tokens_before = lex_sql(fetched_sql)
    fetched_tokens, removed_duplicate_semicolon = remove_one_duplicate_terminal_semicolon(
        fetched_tokens_before
    )
    local_directives = transaction_directives(local_sql)
    fetched_directives = transaction_directives(fetched_sql)
    difference = _first_difference(local_tokens, fetched_tokens)

    return {
        "token_match": difference is None,
        "directive_match": local_directives == fetched_directives,
        "local_token_count": len(local_tokens),
        "fetched_token_count": len(fetched_tokens),
        "removed_duplicate_terminal_semicolon": removed_duplicate_semicolon,
        "local_directives": local_directives,
        "fetched_directives": fetched_directives,
        "first_difference_index": difference[0] if difference else None,
        "local_token": list(difference[1]) if difference and difference[1] else None,
        "fetched_token": list(difference[2]) if difference and difference[2] else None,
    }


def compare_inventory(
    *,
    repo_root: Path,
    fetched_dir: Path,
    csv_path: Path,
    output_dir: Path,
    expected_count: int,
) -> dict[str, Any]:
    """Compare every live-mapped CSV row and persist per-migration evidence."""
    with csv_path.open("r", encoding="utf-8-sig", newline="") as handle:
        reader = csv.DictReader(handle)
        required = {"local_file", "live_version", "live_name"}
        if not reader.fieldnames or not required.issubset(reader.fieldnames):
            raise ValueError("Migration reconciliation CSV is missing required columns.")
        rows = list(reader)

    mapped: list[dict[str, str]] = []
    for row in rows:
        version = (row.get("live_version") or "").strip()
        name = (row.get("live_name") or "").strip()
        if bool(version) != bool(name):
            raise ValueError("A reconciliation CSV row has only one of live_version/live_name.")
        if version and name:
            mapped.append(row)
    if len(mapped) != expected_count:
        raise ValueError(
            f"Expected {expected_count} mapped live migrations; found {len(mapped)}."
        )

    fetched_files = sorted(fetched_dir.glob("*.sql"))
    if len(fetched_files) != expected_count:
        raise ValueError(
            f"Expected {expected_count} fetched SQL files; found {len(fetched_files)}."
        )

    seen: set[tuple[str, str]] = set()
    seen_versions: set[str] = set()
    records: list[dict[str, Any]] = []
    totals = {
        "token_matches": 0,
        "token_mismatches": 0,
        "directive_mismatches": 0,
        "missing_local_sources": 0,
        "missing_fetched_sources": 0,
        "duplicate_terminal_semicolons_removed": 0,
    }
    migrations_dir = repo_root / "supabase" / "migrations"

    for row in mapped:
        version = row["live_version"].strip()
        name = row["live_name"].strip()
        identity = (version, name)
        if identity in seen:
            raise ValueError(f"Duplicate live migration mapping: {version} / {name}.")
        if version in seen_versions:
            raise ValueError(f"Duplicate live migration version: {version}.")
        seen.add(identity)
        seen_versions.add(version)

        local_name = (row.get("local_file") or "").strip()
        expected_name = f"{version}_{name}.sql"
        if not local_name or Path(local_name).name != local_name:
            totals["missing_local_sources"] += 1
            records.append({
                "live_version": version,
                "live_name": name,
                "local_file": local_name,
                "fetched_file": "",
                "status": "missing_local_source",
            })
            continue
        if local_name != expected_name:
            raise ValueError(
                f"Mapped local filename {local_name!r} does not match live identity {expected_name!r}."
            )
        fetched_path = fetched_dir / expected_name
        if not fetched_path.is_file():
            candidates = sorted(fetched_dir.glob(f"{version}_*.sql"))
            if len(candidates) != 1:
                totals["missing_fetched_sources"] += 1
                records.append({
                    "live_version": version,
                    "live_name": name,
                    "local_file": local_name,
                    "fetched_file": "",
                    "status": "missing_fetched_source",
                })
                continue
            fetched_path = candidates[0]

        local_path = migrations_dir / local_name
        if not local_path.is_file():
            totals["missing_local_sources"] += 1
            records.append({
                "live_version": version,
                "live_name": name,
                "local_file": local_name,
                "fetched_file": fetched_path.name,
                "status": "missing_local_source",
            })
            continue

        result = compare_sql_content(
            local_path.read_text(encoding="utf-8"),
            fetched_path.read_text(encoding="utf-8"),
        )
        if result["token_match"]:
            totals["token_matches"] += 1
        else:
            totals["token_mismatches"] += 1
        if not result["directive_match"]:
            totals["directive_mismatches"] += 1
        if result["removed_duplicate_terminal_semicolon"]:
            totals["duplicate_terminal_semicolons_removed"] += 1

        status = (
            "match"
            if result["token_match"] and result["directive_match"]
            else "token_mismatch"
            if not result["token_match"] and result["directive_match"]
            else "directive_mismatch"
            if result["token_match"]
            else "token_and_directive_mismatch"
        )
        records.append({
            "live_version": version,
            "live_name": name,
            "local_file": local_name,
            "fetched_file": fetched_path.name,
            "status": status,
            **result,
        })

    fields = [
        "live_version",
        "live_name",
        "local_file",
        "fetched_file",
        "status",
        "token_match",
        "directive_match",
        "local_token_count",
        "fetched_token_count",
        "removed_duplicate_terminal_semicolon",
        "local_directives",
        "fetched_directives",
        "first_difference_index",
        "local_token",
        "fetched_token",
    ]
    output_dir.mkdir(parents=True, exist_ok=True)
    csv_output = output_dir / "normalized-token-comparison.csv"
    with csv_output.open("w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=fields, extrasaction="ignore")
        writer.writeheader()
        for record in records:
            writer.writerow({
                **record,
                "local_directives": json.dumps(record.get("local_directives", [])),
                "fetched_directives": json.dumps(record.get("fetched_directives", [])),
                "local_token": json.dumps(record.get("local_token")),
                "fetched_token": json.dumps(record.get("fetched_token")),
            })

    summary: dict[str, Any] = {
        "expected_live_rows": expected_count,
        "mapped_rows": len(mapped),
        "fetched_sql_files": len(fetched_files),
        **totals,
        "comparison_csv": str(csv_output),
        "scope": (
            "read-only lexical comparison; not a PostgreSQL parser, full migration replay, "
            "semantic-equivalence proof or production-object verification"
        ),
    }
    output_dir.mkdir(parents=True, exist_ok=True)
    (output_dir / "normalized-token-comparison.json").write_text(
        json.dumps(summary, indent=2) + "\n",
        encoding="utf-8",
    )
    return summary


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--repo-root",
        type=Path,
        default=Path(__file__).resolve().parents[1],
        help="NEXO repository root (default: parent of ci/).",
    )
    parser.add_argument(
        "--fetched-dir",
        type=Path,
        required=True,
        help="Directory containing Supabase CLI-fetched migration SQL files.",
    )
    parser.add_argument(
        "--csv",
        dest="csv_path",
        type=Path,
        default=None,
        help="Migration reconciliation CSV (default: repo-root/docs/MIGRATION_RECONCILIATION.csv).",
    )
    parser.add_argument(
        "--output-dir",
        type=Path,
        default=None,
        help="Evidence output directory (default: parent of fetched-dir).",
    )
    parser.add_argument("--expected-count", type=int, default=112)
    args = parser.parse_args()

    repo_root = args.repo_root.resolve()
    fetched_dir = args.fetched_dir.resolve()
    csv_path = (args.csv_path or repo_root / "docs" / "MIGRATION_RECONCILIATION.csv").resolve()
    output_dir = (args.output_dir or fetched_dir.parent).resolve()

    try:
        summary = compare_inventory(
            repo_root=repo_root,
            fetched_dir=fetched_dir,
            csv_path=csv_path,
            output_dir=output_dir,
            expected_count=args.expected_count,
        )
    except (OSError, ValueError) as error:
        print(f"Migration SQL token comparison failed: {error}", file=sys.stderr)
        return 2

    print(json.dumps(summary, indent=2))
    if (
        summary["token_mismatches"]
        or summary["directive_mismatches"]
        or summary["missing_local_sources"]
        or summary["missing_fetched_sources"]
        or summary["token_matches"] != args.expected_count
    ):
        print(
            "Migration SQL token comparison: FAIL; inspect the preserved CSV/JSON evidence.",
            file=sys.stderr,
        )
        return 1

    print(
        "Migration SQL token comparison: PASS "
        f"({summary['token_matches']}/{args.expected_count} matched; "
        f"{summary['duplicate_terminal_semicolons_removed']} CLI duplicate terminal semicolons normalized)."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
