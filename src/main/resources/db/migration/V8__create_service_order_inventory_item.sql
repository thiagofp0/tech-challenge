-- Peça ou insumo da OS, entidade interna do agregado ServiceOrder
-- (ver docs/modelo-de-dados.md, tabela 7, e ADR-0009)

CREATE TABLE service_order_inventory_item (
    id                UUID          NOT NULL,
    service_order_id  UUID          NOT NULL,
    inventory_item_id UUID          NOT NULL,
    -- Nome e preço copiados do estoque no momento da reserva
    item_name         VARCHAR(120)  NOT NULL,
    unit_price        NUMERIC(12,2) NOT NULL,
    reserved_quantity NUMERIC(10,3) NOT NULL,
    used_quantity     NUMERIC(10,3),
    usage_status      VARCHAR(10)   NOT NULL,
    added_at          TIMESTAMPTZ   NOT NULL,
    resolved_at       TIMESTAMPTZ,

    CONSTRAINT pk_service_order_inventory_item PRIMARY KEY (id),
    CONSTRAINT fk_service_order_inventory_item_service_order FOREIGN KEY (service_order_id)
        REFERENCES service_order (id) ON DELETE CASCADE,
    -- Impede excluir um item de estoque que aparece em alguma OS (ADR-0009)
    CONSTRAINT fk_service_order_inventory_item_inventory_item FOREIGN KEY (inventory_item_id)
        REFERENCES inventory_item (id) ON DELETE RESTRICT,
    CONSTRAINT uq_service_order_inventory_item UNIQUE (service_order_id, inventory_item_id),
    CONSTRAINT ck_service_order_inventory_item_unit_price CHECK (unit_price >= 0),
    CONSTRAINT ck_service_order_inventory_item_reserved_quantity CHECK (reserved_quantity > 0),
    CONSTRAINT ck_service_order_inventory_item_used_quantity CHECK (
        used_quantity IS NULL OR used_quantity BETWEEN 0 AND reserved_quantity
    ),
    CONSTRAINT ck_service_order_inventory_item_usage_status
        CHECK (usage_status IN ('RESERVED', 'USED', 'RELEASED'))
);

-- Verificação do RESTRICT ao excluir um item de estoque
CREATE INDEX ix_service_order_inventory_item_inventory_item_id
    ON service_order_inventory_item (inventory_item_id);
