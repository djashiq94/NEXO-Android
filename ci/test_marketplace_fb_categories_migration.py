from __future__ import annotations

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MIGRATION_SQL = ROOT / "supabase/migrations/20270102070000_nexo_marketplace_fb_categories_and_pricing.sql"


class MarketplaceFbCategoriesMigrationTests(unittest.TestCase):
    def test_migration_preserves_legacy_and_adds_facebook_categories_and_compare_at_price(self):
        sql = MIGRATION_SQL.read_text(encoding="utf-8")
        lowered = sql.lower()
        self.assertIn("drop constraint if exists marketplace_listings_category_check", lowered)
        self.assertIn("add constraint marketplace_listings_category_check", lowered)
        for required in (
            "'Vehicles'",
            "'Electronics'",
            "'Home'",
            "'Fashion'",
            "'Jobs'",
            "'Free'",
            "'Other'",
            "'Rentals'",
            "'Womenswear'",
            "'Menswear'",
            "'Furniture'",
            "'Auto Parts'",
            "'Sporting Goods'",
            "'Toys & Games'",
        ):
            self.assertIn(required, sql)
        self.assertIn("add column if not exists compare_at_price numeric null", lowered)
        self.assertIn("compare_at_price is null or compare_at_price >= 0", lowered)


if __name__ == "__main__":
    unittest.main()
