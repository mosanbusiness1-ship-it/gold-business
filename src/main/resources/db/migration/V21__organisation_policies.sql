-- Organisation legal terms and acceptance
CREATE TABLE IF NOT EXISTS organisation_legal_terms (
    id BIGSERIAL PRIMARY KEY,
    organisation_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    content TEXT NOT NULL,
    version INTEGER NOT NULL DEFAULT 1,
    required BOOLEAN NOT NULL DEFAULT TRUE,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT fk_organisation_legal_terms_org FOREIGN KEY (organisation_id) REFERENCES organisation(id)
);

CREATE TABLE IF NOT EXISTS organisation_legal_terms_acceptance (
    id BIGSERIAL PRIMARY KEY,
    terms_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    accepted_version INTEGER NOT NULL,
    accepted_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_org_terms_acceptance_terms FOREIGN KEY (terms_id) REFERENCES organisation_legal_terms(id),
    CONSTRAINT fk_org_terms_acceptance_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT uk_terms_user_version UNIQUE (terms_id, user_id, accepted_version)
);

-- Organisation benefits and services
CREATE TABLE IF NOT EXISTS organisation_benefit (
    id BIGSERIAL PRIMARY KEY,
    organisation_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    audience VARCHAR(20) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT fk_organisation_benefit_org FOREIGN KEY (organisation_id) REFERENCES organisation(id)
);

-- Align existing type restriction tables with JPA collection column names
ALTER TABLE organisation_supported_product_types
    RENAME COLUMN supported_product_types TO product_type;
ALTER TABLE organisation_supported_need_types
    RENAME COLUMN supported_need_types TO need_type;

CREATE TABLE IF NOT EXISTS organisation_supported_auction_types (
    organisation_id BIGINT NOT NULL,
    auction_type VARCHAR(50) NOT NULL,
    PRIMARY KEY (organisation_id, auction_type),
    CONSTRAINT fk_org_supported_auction_org FOREIGN KEY (organisation_id) REFERENCES organisation(id)
);

CREATE TABLE IF NOT EXISTS organisation_supported_vehicle_types (
    organisation_id BIGINT NOT NULL,
    vehicle_type VARCHAR(50) NOT NULL,
    PRIMARY KEY (organisation_id, vehicle_type)
);
CREATE TABLE IF NOT EXISTS organisation_supported_electronic_types (
    organisation_id BIGINT NOT NULL,
    electronic_type VARCHAR(50) NOT NULL,
    PRIMARY KEY (organisation_id, electronic_type)
);
CREATE TABLE IF NOT EXISTS organisation_supported_fashion_types (
    organisation_id BIGINT NOT NULL,
    fashion_type VARCHAR(50) NOT NULL,
    PRIMARY KEY (organisation_id, fashion_type)
);
CREATE TABLE IF NOT EXISTS organisation_supported_food_categories (
    organisation_id BIGINT NOT NULL,
    food_category VARCHAR(50) NOT NULL,
    PRIMARY KEY (organisation_id, food_category)
);
CREATE TABLE IF NOT EXISTS organisation_supported_realestate_types (
    organisation_id BIGINT NOT NULL,
    realestate_type VARCHAR(50) NOT NULL,
    PRIMARY KEY (organisation_id, realestate_type)
);

CREATE INDEX IF NOT EXISTS idx_org_legal_terms_org ON organisation_legal_terms(organisation_id);
CREATE INDEX IF NOT EXISTS idx_org_benefit_org ON organisation_benefit(organisation_id);
