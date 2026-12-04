-- Agregado ServiceOrder: OS, serviços, peças/insumos e orçamento
-- (ver docs/modelo-de-dados.md, ADR-0006, ADR-0009 e ADR-0010)

CREATE TABLE service_order (
    id                    UUID        NOT NULL,
    customer_id           UUID        NOT NULL,
    vehicle_id            UUID        NOT NULL,
    -- Preenchido quando um mecânico inicia o diagnóstico
    mechanic_id           UUID,
    status                VARCHAR(20) NOT NULL,
    notes                 TEXT,
    opened_at             TIMESTAMPTZ NOT NULL,
    diagnosis_started_at  TIMESTAMPTZ,
    diagnosis_finished_at TIMESTAMPTZ,
    execution_started_at  TIMESTAMPTZ,
    execution_finished_at TIMESTAMPTZ,
    finished_at           TIMESTAMPTZ,
    delivered_at          TIMESTAMPTZ,
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    version               BIGINT      NOT NULL,

    CONSTRAINT pk_service_order PRIMARY KEY (id),
    CONSTRAINT fk_service_order_customer FOREIGN KEY (customer_id)
        REFERENCES customer (id) ON DELETE RESTRICT,
    CONSTRAINT fk_service_order_vehicle FOREIGN KEY (vehicle_id)
        REFERENCES vehicle (id) ON DELETE RESTRICT,
    CONSTRAINT fk_service_order_mechanic FOREIGN KEY (mechanic_id)
        REFERENCES app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_service_order_status CHECK (status IN (
        'RECEIVED', 'IN_DIAGNOSIS', 'AWAITING_APPROVAL', 'IN_PROGRESS', 'FINISHED', 'DELIVERED'
    )),
    CONSTRAINT ck_service_order_execution_period CHECK (
        execution_finished_at IS NULL OR execution_finished_at >= execution_started_at
    )
);

CREATE INDEX ix_service_order_status ON service_order (status);
CREATE INDEX ix_service_order_vehicle_id ON service_order (vehicle_id);
CREATE INDEX ix_service_order_customer_id ON service_order (customer_id);
CREATE INDEX ix_service_order_mechanic_id ON service_order (mechanic_id);

CREATE TABLE service_order_service (
    id                    UUID          NOT NULL,
    service_order_id      UUID          NOT NULL,
    repair_service_id     UUID          NOT NULL,
    -- Nome e preço copiados do catálogo no momento da inclusão
    service_name          VARCHAR(120)  NOT NULL,
    unit_price            NUMERIC(12,2) NOT NULL,
    quantity              INTEGER       NOT NULL DEFAULT 1,
    requested_by_customer BOOLEAN       NOT NULL,
    added_at              TIMESTAMPTZ   NOT NULL,

    CONSTRAINT pk_service_order_service PRIMARY KEY (id),
    CONSTRAINT fk_service_order_service_service_order FOREIGN KEY (service_order_id)
        REFERENCES service_order (id) ON DELETE CASCADE,
    CONSTRAINT fk_service_order_service_repair_service FOREIGN KEY (repair_service_id)
        REFERENCES repair_service (id) ON DELETE RESTRICT,
    CONSTRAINT uq_service_order_service UNIQUE (service_order_id, repair_service_id),
    CONSTRAINT ck_service_order_service_unit_price CHECK (unit_price >= 0),
    CONSTRAINT ck_service_order_service_quantity CHECK (quantity > 0)
);

CREATE INDEX ix_service_order_service_repair_service_id
    ON service_order_service (repair_service_id);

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

CREATE INDEX ix_service_order_inventory_item_inventory_item_id
    ON service_order_inventory_item (inventory_item_id);

CREATE TABLE quote (
    service_order_id    UUID          NOT NULL,
    services_total      NUMERIC(12,2) NOT NULL,
    parts_total         NUMERIC(12,2) NOT NULL,
    total_amount        NUMERIC(12,2) NOT NULL,
    status              VARCHAR(10)   NOT NULL,
    -- SHA-256 (hex) do token de decisão enviado por e-mail; o token em texto nunca é gravado
    decision_token_hash CHAR(64),
    generated_at        TIMESTAMPTZ   NOT NULL,
    decided_at          TIMESTAMPTZ,

    CONSTRAINT pk_quote PRIMARY KEY (service_order_id),
    CONSTRAINT fk_quote_service_order FOREIGN KEY (service_order_id)
        REFERENCES service_order (id) ON DELETE CASCADE,
    CONSTRAINT uq_quote_decision_token_hash UNIQUE (decision_token_hash),
    CONSTRAINT ck_quote_services_total CHECK (services_total >= 0),
    CONSTRAINT ck_quote_parts_total CHECK (parts_total >= 0),
    CONSTRAINT ck_quote_total_amount CHECK (total_amount >= 0),
    CONSTRAINT ck_quote_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT ck_quote_decision CHECK ((status = 'PENDING') = (decided_at IS NULL))
);
