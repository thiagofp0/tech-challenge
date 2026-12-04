-- Usuários internos (ver docs/modelo-de-dados.md e ADR-0008)
-- O primeiro administrador é criado na inicialização da aplicação, não aqui.

CREATE TABLE app_user (
    id            UUID         NOT NULL,
    username      VARCHAR(50)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    name          VARCHAR(150) NOT NULL,
    role          VARCHAR(15)  NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT true,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT pk_app_user PRIMARY KEY (id),
    CONSTRAINT uq_app_user_username UNIQUE (username),
    CONSTRAINT ck_app_user_role CHECK (role IN ('ATTENDANT', 'MECHANIC', 'ADMINISTRATOR'))
);
