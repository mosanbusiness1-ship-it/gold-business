CREATE TABLE IF NOT EXISTS business_orders (
    id BIGSERIAL PRIMARY KEY,
    buyer_id BIGINT NOT NULL,
    seller_id BIGINT NOT NULL,
    organisation_id BIGINT,
    need_id BIGINT,
    auction_id BIGINT,
    total_amount NUMERIC(12,2) NOT NULL,
    currency VARCHAR(20) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    paid_at TIMESTAMP,
    cancelled_at TIMESTAMP,
    cancellation_reason TEXT,
    version BIGINT,
    CONSTRAINT fk_business_order_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
    CONSTRAINT fk_business_order_seller FOREIGN KEY (seller_id) REFERENCES users(id),
    CONSTRAINT fk_business_order_organisation FOREIGN KEY (organisation_id) REFERENCES organisation(id),
    CONSTRAINT fk_business_order_need FOREIGN KEY (need_id) REFERENCES abstract_user_need(id),
    CONSTRAINT fk_business_order_auction FOREIGN KEY (auction_id) REFERENCES cautions(id)
);

CREATE INDEX IF NOT EXISTS idx_business_orders_buyer ON business_orders(buyer_id);
CREATE INDEX IF NOT EXISTS idx_business_orders_seller ON business_orders(seller_id);
CREATE INDEX IF NOT EXISTS idx_business_orders_organisation ON business_orders(organisation_id);

CREATE TABLE IF NOT EXISTS order_items (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INTEGER NOT NULL,
    unit_price NUMERIC(12,2) NOT NULL,
    total_price NUMERIC(12,2) NOT NULL,
    CONSTRAINT fk_order_item_order FOREIGN KEY (order_id) REFERENCES business_orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_order_item_product FOREIGN KEY (product_id) REFERENCES abstract_product(id)
);

CREATE INDEX IF NOT EXISTS idx_order_items_order ON order_items(order_id);
CREATE INDEX IF NOT EXISTS idx_order_items_product ON order_items(product_id);

CREATE TABLE IF NOT EXISTS order_payment_confirmations (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL,
    party_type VARCHAR(30) NOT NULL,
    party_user_id BIGINT,
    organisation_id BIGINT,
    status VARCHAR(30) NOT NULL,
    reason TEXT,
    acted_at TIMESTAMP,
    CONSTRAINT uk_order_party UNIQUE (order_id, party_type),
    CONSTRAINT fk_order_confirmation_order FOREIGN KEY (order_id) REFERENCES business_orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_order_confirmation_user FOREIGN KEY (party_user_id) REFERENCES users(id),
    CONSTRAINT fk_order_confirmation_organisation FOREIGN KEY (organisation_id) REFERENCES organisation(id)
);

CREATE INDEX IF NOT EXISTS idx_order_confirmation_order ON order_payment_confirmations(order_id);
