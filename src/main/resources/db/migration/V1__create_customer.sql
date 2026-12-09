-- Cliente (ver docs/modelo-de-dados.md, tabela 1)

CREATE TABLE customer (
    id              UUID         NOT NULL,
    name            VARCHAR(150) NOT NULL,
    document_type   VARCHAR(4)   NOT NULL,
    -- Sem pontos, barra ou traço; texto porque o CNPJ pode ser alfanumérico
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
