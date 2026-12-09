-- Veículo (ver docs/modelo-de-dados.md, tabela 2)

CREATE TABLE vehicle (
    id            UUID        NOT NULL,
    customer_id   UUID        NOT NULL,
    license_plate VARCHAR(7)  NOT NULL,
    brand         VARCHAR(50) NOT NULL,
    model         VARCHAR(80) NOT NULL,
    model_year    SMALLINT    NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    version       BIGINT      NOT NULL,

    CONSTRAINT pk_vehicle PRIMARY KEY (id),
    CONSTRAINT fk_vehicle_customer FOREIGN KEY (customer_id)
        REFERENCES customer (id) ON DELETE RESTRICT,
    CONSTRAINT uq_vehicle_license_plate UNIQUE (license_plate),
    -- Padrão antigo (ABC1234) ou Mercosul (ABC1D23), maiúsculas e sem hífen
    CONSTRAINT ck_vehicle_license_plate_format
        CHECK (license_plate ~ '^[A-Z]{3}[0-9][A-Z0-9][0-9]{2}$'),
    CONSTRAINT ck_vehicle_model_year CHECK (model_year >= 1900)
);

-- Tela "veículos do cliente"
CREATE INDEX ix_vehicle_customer_id ON vehicle (customer_id);
