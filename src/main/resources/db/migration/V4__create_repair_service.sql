-- Serviço do catálogo (ver docs/modelo-de-dados.md, tabela 3)

CREATE TABLE repair_service (
    id          UUID          NOT NULL,
    name        VARCHAR(120)  NOT NULL,
    description TEXT,
    price       NUMERIC(12,2) NOT NULL,
    -- Serviço usado em alguma OS não é excluído, é inativado
    active      BOOLEAN       NOT NULL DEFAULT true,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version     BIGINT        NOT NULL,

    CONSTRAINT pk_repair_service PRIMARY KEY (id),
    CONSTRAINT uq_repair_service_name UNIQUE (name),
    CONSTRAINT ck_repair_service_price CHECK (price >= 0)
);
