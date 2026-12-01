CREATE TABLE inventory_item (
    id                 UUID PRIMARY KEY,
    name               VARCHAR(120)   NOT NULL,
    type               VARCHAR(10)    NOT NULL CHECK (type IN ('PART', 'SUPPLY')),
    price              NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    quantity           INTEGER        NOT NULL DEFAULT 0 CHECK (quantity >= 0),
    reserved_quantity  INTEGER        NOT NULL DEFAULT 0 CHECK (reserved_quantity >= 0),
    version            BIGINT         NOT NULL DEFAULT 0,   -- @Version: optimistic locking
    CHECK (reserved_quantity <= quantity)
);

CREATE TABLE stock_movement (
    id                 UUID PRIMARY KEY,
    inventory_item_id  UUID        NOT NULL REFERENCES inventory_item (id),
    type               VARCHAR(12) NOT NULL CHECK (type IN ('ENTRY', 'RESERVATION', 'RELEASE', 'WRITE_OFF')),
    quantity           INTEGER     NOT NULL CHECK (quantity > 0),
    service_order_id   UUID,
    occurred_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_stock_movement_item ON stock_movement (inventory_item_id);
