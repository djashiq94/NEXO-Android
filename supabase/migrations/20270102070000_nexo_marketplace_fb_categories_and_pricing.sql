-- Expand marketplace_listings categories to support Facebook Marketplace categories
-- and add optional compare_at_price for discount strikethrough pricing.

begin;

alter table public.marketplace_listings
    drop constraint if exists marketplace_listings_category_check;

alter table public.marketplace_listings
    add constraint marketplace_listings_category_check
    check (
        category = any (array[
            'Vehicles'::text,
            'Electronics'::text,
            'Home'::text,
            'Fashion'::text,
            'Jobs'::text,
            'Free'::text,
            'Other'::text,
            'Rentals'::text,
            'Womenswear'::text,
            'Menswear'::text,
            'Furniture'::text,
            'Antiques & Collectibles'::text,
            'Arts & Crafts'::text,
            'Auto Parts'::text,
            'Baby'::text,
            'Books, Movies & Music'::text,
            'Garage Sale'::text,
            'Health & Beauty'::text,
            'Home & Kitchen'::text,
            'Home Improvement'::text,
            'Housing for Sale'::text,
            'Jewelry & Watches'::text,
            'Kidswear & Baby'::text,
            'Luggage & Bags'::text,
            'Miscellaneous'::text,
            'Musical Instruments'::text,
            'Patio & Garden'::text,
            'Pet Supplies'::text,
            'Sporting Goods'::text,
            'Toys & Games'::text
        ])
    );

alter table public.marketplace_listings
    add column if not exists compare_at_price numeric null;

alter table public.marketplace_listings
    drop constraint if exists marketplace_listings_compare_at_price_check;

alter table public.marketplace_listings
    add constraint marketplace_listings_compare_at_price_check
    check (compare_at_price is null or compare_at_price >= 0);

commit;
