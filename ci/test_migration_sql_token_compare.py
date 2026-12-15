from __future__ import annotations

import csv
import tempfile
import unittest
from pathlib import Path

from compare_migration_sql_tokens import (
    compare_inventory,
    compare_sql_content,
    lex_sql,
    remove_one_duplicate_terminal_semicolon,
    transaction_directives,
)


class MigrationSqlTokenLexerTests(unittest.TestCase):
    def test_ignores_whitespace_and_ordinary_line_and_block_comments(self) -> None:
        left = "SELECT  1 -- a comment\nFROM /* ordinary */ public.Users;"
        right = "select 1 from public.users;"
        result = compare_sql_content(left, right)
        self.assertTrue(result["token_match"])

    def test_normalizes_unquoted_word_case_but_not_quoted_identifiers(self) -> None:
        self.assertTrue(compare_sql_content("CREATE TABLE Foo (bar int);", "create table foo (BAR INT);")["token_match"])
        self.assertFalse(compare_sql_content('SELECT "Foo";', 'select "foo";')["token_match"])

    def test_preserves_string_literal_contents_and_case(self) -> None:
        self.assertFalse(compare_sql_content("SELECT 'NEXO';", "select 'nexo';")["token_match"])

    def test_lexes_function_bodies_but_preserves_inner_string_literals(self) -> None:
        left = "CREATE FUNCTION f() RETURNS text AS $body$ SELECT 'A'; $body$ LANGUAGE sql;"
        formatted = (
            "create function f() returns text as $other$ "
            "-- formatting-only comment\n select  'A' ; $other$ language sql;"
        )
        changed_literal = "create function f() returns text as $body$ SELECT 'a'; $body$ language sql;"
        changed_code = "create function f() returns text as $body$ SELECT 'A'::text; $body$ language sql;"
        self.assertTrue(compare_sql_content(left, formatted)["token_match"])
        self.assertFalse(compare_sql_content(left, changed_literal)["token_match"])
        self.assertFalse(compare_sql_content(left, changed_code)["token_match"])

    def test_lexes_do_blocks_including_optional_language_clause(self) -> None:
        delimiter = chr(36) * 2
        left = "DO $body$ BEGIN -- local note\n PERFORM 'NEXO'; END; $body$;"
        right = (
            "do language plpgsql " + delimiter
            + " begin perform 'NEXO'; end; " + delimiter + ";"
        )
        self.assertTrue(compare_sql_content(left, right)["token_match"])

    def test_do_language_is_not_normalized_when_explicitly_different(self) -> None:
        delimiter = chr(36) * 2
        default = "DO " + delimiter + " SELECT 1; " + delimiter + ";"
        different = (
            "DO LANGUAGE sql " + delimiter
            + " SELECT 1; " + delimiter + ";"
        )
        self.assertFalse(compare_sql_content(default, different)["token_match"])

    def test_keeps_non_code_dollar_quoted_literals_exact(self) -> None:
        left = "SELECT $body$ keep  these spaces $body$;"
        changed = "SELECT $body$ keep these spaces $body$;"
        self.assertFalse(compare_sql_content(left, changed)["token_match"])

    def test_preserves_optimizer_hints_inside_function_code(self) -> None:
        delimiter = chr(36) * 2
        with_hint = (
            "CREATE FUNCTION f() RETURNS int AS " + delimiter
            + " SELECT /*+ IndexScan(t) */ 1; " + delimiter + " LANGUAGE sql;"
        )
        without_hint = (
            "CREATE FUNCTION f() RETURNS int AS " + delimiter
            + " SELECT 1; " + delimiter + " LANGUAGE sql;"
        )
        self.assertFalse(compare_sql_content(with_hint, without_hint)["token_match"])

    def test_preserves_postgres_operators_as_distinct_tokens(self) -> None:
        tokens = lex_sql("payload::jsonb->>'event_id' @> '{}'::jsonb")
        operators = [value for kind, value in tokens if kind == "operator"]
        self.assertEqual(operators, ["::", "->>", "@>", "::"])

    def test_preserves_optimizer_hints(self) -> None:
        self.assertFalse(
            compare_sql_content(
                "SELECT /*+ IndexScan(t) */ * FROM t;",
                "SELECT * FROM t;",
            )["token_match"]
        )

    def test_ignores_nested_ordinary_block_comments(self) -> None:
        self.assertTrue(
            compare_sql_content(
                "SELECT /* outer /* nested */ tail */ 1;",
                "select 1;",
            )["token_match"]
        )

    def test_escape_string_with_backslash_quote_is_scanned_as_one_literal(self) -> None:
        result = compare_sql_content(r"SELECT E'it\'s NEXO';", r"select E'it\'s NEXO';")
        self.assertTrue(result["token_match"])

    def test_unicode_escape_string_and_identifier_keep_their_prefix(self) -> None:
        self.assertTrue(
            compare_sql_content(
                r"""SELECT U&'d\0061t\+000061', U&"d\0061t\+000061";""",
                r"""select U&'d\0061t\+000061', U&"d\0061t\+000061";""",
            )["token_match"]
        )

    def test_removes_exactly_one_duplicate_terminal_semicolon(self) -> None:
        result = compare_sql_content("SELECT 1;", "select 1;;")
        self.assertTrue(result["token_match"])
        self.assertTrue(result["removed_duplicate_terminal_semicolon"])

    def test_does_not_remove_more_than_one_duplicate_terminal_semicolon(self) -> None:
        result = compare_sql_content("SELECT 1;", "select 1;;;")
        self.assertFalse(result["token_match"])
        normalized, removed = remove_one_duplicate_terminal_semicolon(
            lex_sql("select 1;;;")
        )
        self.assertTrue(removed)
        self.assertEqual(normalized[-2:], [("punctuation", ";"), ("punctuation", ";")])

    def test_compares_pg_delta_transaction_directive_separately(self) -> None:
        left = "-- pg-delta: transaction=false\nSELECT 1;"
        same = "-- pg-delta: transaction=false\nselect 1;;"
        different = "-- pg-delta: transaction=true\nselect 1;;"
        self.assertEqual(transaction_directives(left), ["false"])
        self.assertTrue(compare_sql_content(left, same)["directive_match"])
        self.assertFalse(compare_sql_content(left, different)["directive_match"])

    def test_reads_block_comment_directives_but_ignores_directive_text_in_literals(self) -> None:
        block = "/* pg-delta: transaction=false */ SELECT 1;"
        literal = "SELECT '-- pg-delta: transaction=true', $body$-- pg-delta: transaction=true$body$;"
        self.assertEqual(transaction_directives(block), ["false"])
        self.assertEqual(transaction_directives(literal), [])

    def test_lexes_backtick_and_colon_operator_characters(self) -> None:
        tokens = lex_sql("SELECT a ` b, value::text;")
        operators = [value for kind, value in tokens if kind == "operator"]
        self.assertEqual(operators, ["`", "::"])


class MigrationSqlTokenInventoryTests(unittest.TestCase):
    def test_compares_mapped_local_and_fetched_file_and_writes_evidence(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            local_dir = root / "supabase" / "migrations"
            fetched_dir = root / "fetched"
            docs_dir = root / "docs"
            output_dir = root / "evidence"
            local_dir.mkdir(parents=True)
            fetched_dir.mkdir()
            docs_dir.mkdir()

            filename = "20261201000000_example.sql"
            (local_dir / filename).write_text(
                "-- pg-delta: transaction=false\nCREATE TABLE Example (id int);",
                encoding="utf-8",
            )
            (fetched_dir / filename).write_text(
                "-- pg-delta: transaction=false\ncreate table example (id int);;",
                encoding="utf-8",
            )
            csv_path = docs_dir / "MIGRATION_RECONCILIATION.csv"
            with csv_path.open("w", encoding="utf-8", newline="") as handle:
                writer = csv.writer(handle)
                writer.writerow(["local_file", "live_version", "live_name"])
                writer.writerow([filename, "20261201000000", "example"])

            summary = compare_inventory(
                repo_root=root,
                fetched_dir=fetched_dir,
                csv_path=csv_path,
                output_dir=output_dir,
                expected_count=1,
            )
            self.assertEqual(summary["token_matches"], 1)
            self.assertEqual(summary["directive_mismatches"], 0)
            self.assertTrue((output_dir / "normalized-token-comparison.csv").is_file())
            self.assertTrue((output_dir / "normalized-token-comparison.json").is_file())

    def test_rejects_a_wrong_expected_mapped_count(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            fetched_dir = root / "fetched"
            docs_dir = root / "docs"
            fetched_dir.mkdir()
            docs_dir.mkdir()
            csv_path = docs_dir / "MIGRATION_RECONCILIATION.csv"
            with csv_path.open("w", encoding="utf-8", newline="") as handle:
                writer = csv.writer(handle)
                writer.writerow(["local_file", "live_version", "live_name"])
                writer.writerow(["20261201000000_example.sql", "20261201000000", "example"])
            with self.assertRaisesRegex(ValueError, "Expected 2 mapped"):
                compare_inventory(
                    repo_root=root,
                    fetched_dir=fetched_dir,
                    csv_path=csv_path,
                    output_dir=root / "evidence",
                    expected_count=2,
                )


    def test_rejects_partial_live_mapping_fields(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            fetched_dir = root / "fetched"
            docs_dir = root / "docs"
            fetched_dir.mkdir()
            docs_dir.mkdir()
            csv_path = docs_dir / "MIGRATION_RECONCILIATION.csv"
            with csv_path.open("w", encoding="utf-8", newline="") as handle:
                writer = csv.writer(handle)
                writer.writerow(["local_file", "live_version", "live_name"])
                writer.writerow(["20261201000000_example.sql", "20261201000000", ""])
            with self.assertRaisesRegex(ValueError, "only one of live_version/live_name"):
                compare_inventory(
                    repo_root=root,
                    fetched_dir=fetched_dir,
                    csv_path=csv_path,
                    output_dir=root / "evidence",
                    expected_count=1,
                )


if __name__ == "__main__":
    unittest.main(verbosity=2)
