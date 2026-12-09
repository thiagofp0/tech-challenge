-- Orçamento da OS, entidade interna do agregado ServiceOrder
-- (ver docs/modelo-de-dados.md, tabela 8, e ADR-0010)

CREATE TABLE quote (
    -- Também é a chave: cada OS tem no máximo um orçamento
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
