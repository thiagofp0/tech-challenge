-- Peça ou insumo em estoque (ver docs/modelo-de-dados.md, tabela 4, e ADR-0009)

CREATE TABLE inventory_item (
    id                UUID          NOT NULL,
    name              VARCHAR(120)  NOT NULL,
    description       TEXT,
    type              VARCHAR(10)   NOT NULL,
    unit_of_measure   VARCHAR(10)   NOT NULL,
    unit_price        NUMERIC(12,2) NOT NULL,
    on_hand_quantity  NUMERIC(10,3) NOT NULL DEFAULT 0,
    reserved_quantity NUMERIC(10,3) NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version           BIGINT        NOT NULL,

    CONSTRAINT pk_inventory_item PRIMARY KEY (id),
    CONSTRAINT ck_inventory_item_type CHECK (type IN ('PART', 'SUPPLY')),
    CONSTRAINT ck_inventory_item_unit_of_measure
        CHECK (unit_of_measure IN ('UNIT', 'LITER', 'KILOGRAM', 'METER')),
    CONSTRAINT ck_inventory_item_unit_price CHECK (unit_price >= 0),
    CONSTRAINT ck_inventory_item_on_hand_quantity CHECK (on_hand_quantity >= 0),
    CONSTRAINT ck_inventory_item_reserved_quantity CHECK (reserved_quantity >= 0),
    -- Disponível (em mãos - reservado) nunca fica negativo
    CONSTRAINT ck_inventory_item_reserved_within_on_hand
        CHECK (reserved_quantity <= on_hand_quantity)
);
