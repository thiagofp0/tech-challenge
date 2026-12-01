CREATE TABLE customer (
    id           UUID PRIMARY KEY,
    tax_id       VARCHAR(14)  NOT NULL UNIQUE,   -- digits only (CPF 11 / CNPJ 14)
    person_type  VARCHAR(10)  NOT NULL CHECK (person_type IN ('INDIVIDUAL', 'COMPANY')),
    name         VARCHAR(150) NOT NULL,
    email        VARCHAR(150) NOT NULL,
    phone        VARCHAR(20),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE vehicle (
    id             UUID PRIMARY KEY,
    customer_id    UUID        NOT NULL REFERENCES customer (id),
    license_plate  VARCHAR(7)  NOT NULL UNIQUE,  -- normalized, no hyphen
    brand          VARCHAR(60) NOT NULL,
    model          VARCHAR(60) NOT NULL,
    year           SMALLINT    NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_vehicle_customer ON vehicle (customer_id);

CREATE TABLE repair_service (
    id           UUID PRIMARY KEY,
    name         VARCHAR(120)  NOT NULL UNIQUE,
    description  TEXT,
    price        NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    active       BOOLEAN       NOT NULL DEFAULT TRUE
);
