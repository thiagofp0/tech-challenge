CREATE TABLE service_order (
    id            UUID PRIMARY KEY,
    number        BIGSERIAL      NOT NULL UNIQUE,  -- customer-friendly number
    customer_id   UUID           NOT NULL REFERENCES customer (id),
    vehicle_id    UUID           NOT NULL REFERENCES vehicle (id),
    status        VARCHAR(25)    NOT NULL CHECK (status IN
                  ('RECEIVED', 'IN_DIAGNOSIS', 'AWAITING_APPROVAL',
                   'IN_PROGRESS', 'FINISHED', 'DELIVERED')),
    total_amount  NUMERIC(12, 2) NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    version       BIGINT         NOT NULL DEFAULT 0
);
CREATE INDEX idx_service_order_status ON service_order (status);

CREATE TABLE service_order_service (
    id                 UUID PRIMARY KEY,
    service_order_id   UUID           NOT NULL REFERENCES service_order (id) ON DELETE CASCADE,
    repair_service_id  UUID           NOT NULL REFERENCES repair_service (id),
    unit_price         NUMERIC(12, 2) NOT NULL,   -- price frozen at quote time
    quantity           INTEGER        NOT NULL DEFAULT 1 CHECK (quantity > 0),
    requested          BOOLEAN        NOT NULL    -- requested vs. not requested by the customer
);

CREATE TABLE service_order_item (
    id                 UUID PRIMARY KEY,
    service_order_id   UUID           NOT NULL REFERENCES service_order (id) ON DELETE CASCADE,
    inventory_item_id  UUID           NOT NULL REFERENCES inventory_item (id),
    unit_price         NUMERIC(12, 2) NOT NULL,
    quantity           INTEGER        NOT NULL CHECK (quantity > 0)
);

CREATE TABLE quote (
    id                UUID PRIMARY KEY,
    service_order_id  UUID           NOT NULL REFERENCES service_order (id),
    total_amount      NUMERIC(12, 2) NOT NULL,
    status            VARCHAR(10)    NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    generated_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    decided_at        TIMESTAMPTZ
);

CREATE TABLE service_order_status_history (
    id                UUID PRIMARY KEY,
    service_order_id  UUID        NOT NULL REFERENCES service_order (id) ON DELETE CASCADE,
    from_status       VARCHAR(25),
    to_status         VARCHAR(25) NOT NULL,
    occurred_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_status_history_order ON service_order_status_history (service_order_id, occurred_at);
