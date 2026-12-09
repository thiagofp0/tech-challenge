-- Serviço incluído na OS, entidade interna do agregado ServiceOrder
-- (ver docs/modelo-de-dados.md, tabela 6)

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
    -- Impede excluir um serviço do catálogo usado em alguma OS (ele é inativado)
    CONSTRAINT fk_service_order_service_repair_service FOREIGN KEY (repair_service_id)
        REFERENCES repair_service (id) ON DELETE RESTRICT,
    CONSTRAINT uq_service_order_service UNIQUE (service_order_id, repair_service_id),
    CONSTRAINT ck_service_order_service_unit_price CHECK (unit_price >= 0),
    CONSTRAINT ck_service_order_service_quantity CHECK (quantity > 0)
);

-- Verificação do RESTRICT ao excluir um serviço do catálogo
CREATE INDEX ix_service_order_service_repair_service_id
    ON service_order_service (repair_service_id);
