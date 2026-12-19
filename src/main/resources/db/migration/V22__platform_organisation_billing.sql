-- SaaS platform billing is intentionally separate from organisation-defined sales commissions.
CREATE TABLE IF NOT EXISTS organisation_billing_configuration (
    id BIGSERIAL PRIMARY KEY,
    organisation_id BIGINT NOT NULL REFERENCES organisation(id),
    commission_percent NUMERIC(5,2) NOT NULL CHECK (commission_percent >= 0 AND commission_percent <= 100),
    billing_frequency VARCHAR(20) NOT NULL CHECK (billing_frequency IN ('PER_TRANSACTION', 'DAILY', 'WEEKLY', 'MONTHLY')),
    effective_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_org_billing_effective_at UNIQUE (organisation_id, effective_at)
);
CREATE INDEX IF NOT EXISTS idx_org_billing_effective
    ON organisation_billing_configuration (organisation_id, effective_at DESC);

ALTER TABLE business_orders
    ADD COLUMN IF NOT EXISTS platform_billing_configuration_id BIGINT REFERENCES organisation_billing_configuration(id),
    ADD COLUMN IF NOT EXISTS platform_commission_percent NUMERIC(5,2),
    ADD COLUMN IF NOT EXISTS platform_commission_amount NUMERIC(12,2),
    ADD COLUMN IF NOT EXISTS platform_billing_frequency VARCHAR(20);

CREATE TABLE IF NOT EXISTS organisation_billing_invoice (
    id BIGSERIAL PRIMARY KEY,
    organisation_id BIGINT NOT NULL REFERENCES organisation(id),
    billing_frequency VARCHAR(20) NOT NULL,
    currency VARCHAR(20) NOT NULL,
    period_start TIMESTAMP,
    period_end TIMESTAMP,
    revenue_total NUMERIC(14,2) NOT NULL,
    commission_total NUMERIC(14,2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    issued_at TIMESTAMP,
    due_at TIMESTAMP,
    paid_at TIMESTAMP,
    CONSTRAINT uk_billing_invoice_period_currency UNIQUE (organisation_id, billing_frequency, period_start, currency)
);
CREATE INDEX IF NOT EXISTS idx_billing_invoice_org_created
    ON organisation_billing_invoice (organisation_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_billing_invoice_due_status
    ON organisation_billing_invoice (status, due_at);

CREATE TABLE IF NOT EXISTS organisation_billing_invoice_line (
    id BIGSERIAL PRIMARY KEY,
    invoice_id BIGINT NOT NULL REFERENCES organisation_billing_invoice(id) ON DELETE CASCADE,
    business_order_id BIGINT NOT NULL UNIQUE REFERENCES business_orders(id),
    revenue_amount NUMERIC(14,2) NOT NULL,
    commission_amount NUMERIC(14,2) NOT NULL,
    CONSTRAINT uk_billing_invoice_line_order UNIQUE (business_order_id)
);
CREATE INDEX IF NOT EXISTS idx_billing_invoice_line_invoice
    ON organisation_billing_invoice_line (invoice_id);
