-- V15: Allow reviews without requiring an order upfront, adjust unique constraint to one review per user per product, and default approved to TRUE.
ALTER TABLE reviews MODIFY COLUMN order_id BIGINT NULL;
ALTER TABLE reviews DROP INDEX uk_review_user_product_order;
ALTER TABLE reviews ADD CONSTRAINT uk_review_user_product UNIQUE (user_id, product_id);
ALTER TABLE reviews ALTER COLUMN approved SET DEFAULT TRUE;
