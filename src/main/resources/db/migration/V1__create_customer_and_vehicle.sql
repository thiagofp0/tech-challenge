-- Clientes e veículos (ver docs/modelo-de-dados.md)

CREATE TABLE customer (
    id              UUID         NOT NULL,
    name            VARCHAR(150) NOT NULL,
    document_type   VARCHAR(4)   NOT NULL,
    document_number VARCHAR(14)  NOT NULL,
    email           VARCHAR(254) NOT NULL,
    phone           VARCHAR(20),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version         BIGINT       NOT NULL,

    CONSTRAINT pk_customer PRIMARY KEY (id),
    CONSTRAINT uq_customer_document UNIQUE (document_type, document_number),
    CONSTRAINT ck_customer_document_type CHECK (document_type IN ('CPF', 'CNPJ')),
    CONSTRAINT ck_customer_document_number_length CHECK (
        (document_type = 'CPF' AND length(document_number) = 11)
        OR (document_type = 'CNPJ' AND length(document_number) = 14)
    )
);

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

CREATE INDEX ix_vehicle_customer_id ON vehicle (customer_id);
