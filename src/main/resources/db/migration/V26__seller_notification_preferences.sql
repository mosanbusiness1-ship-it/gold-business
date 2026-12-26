CREATE TABLE IF NOT EXISTS seller_notification_preferences (
    user_id BIGINT PRIMARY KEY,
    CONSTRAINT fk_seller_notification_preferences_user
        FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS seller_notification_categories (
    user_id BIGINT NOT NULL,
    product_type VARCHAR(30) NOT NULL,
    PRIMARY KEY (user_id, product_type),
    CONSTRAINT fk_seller_notification_categories_user
        FOREIGN KEY (user_id) REFERENCES seller_notification_preferences(user_id)
);

CREATE TABLE IF NOT EXISTS seller_notification_subcategories (
    user_id BIGINT NOT NULL,
    subcategory VARCHAR(100) NOT NULL,
    PRIMARY KEY (user_id, subcategory),
    CONSTRAINT fk_seller_notification_subcategories_user
        FOREIGN KEY (user_id) REFERENCES seller_notification_preferences(user_id)
);

CREATE TABLE IF NOT EXISTS seller_notification_zones (
    user_id BIGINT NOT NULL,
    zone VARCHAR(255) NOT NULL,
    PRIMARY KEY (user_id, zone),
    CONSTRAINT fk_seller_notification_zones_user
        FOREIGN KEY (user_id) REFERENCES seller_notification_preferences(user_id)
);

ALTER TABLE abstract_user_need ADD COLUMN IF NOT EXISTS target_city VARCHAR(120);
