ALTER TABLE organisation_rating_summary
    ADD COLUMN IF NOT EXISTS total_customer_reviews integer,
    ADD COLUMN IF NOT EXISTS verified_purchase_reviews integer;