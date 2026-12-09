-- Histórico de status da OS, entidade interna do agregado ServiceOrder
-- (ver docs/modelo-de-dados.md, tabela 9, e ADR-0006)

CREATE TABLE service_order_status_history (
    id               UUID        NOT NULL,
    service_order_id UUID        NOT NULL,
    -- Nulo só na abertura da OS (passagem para RECEIVED)
    from_status      VARCHAR(20),
    to_status        VARCHAR(20) NOT NULL,
    changed_at       TIMESTAMPTZ NOT NULL,
    -- Usuário que executou o comando; nulo quando a mudança vem do cliente
    -- (decisão do orçamento pelo link do e-mail, ADR-0010)
    changed_by       UUID,

    CONSTRAINT pk_service_order_status_history PRIMARY KEY (id),
    CONSTRAINT fk_service_order_status_history_service_order FOREIGN KEY (service_order_id)
        REFERENCES service_order (id) ON DELETE CASCADE,
    CONSTRAINT fk_service_order_status_history_changed_by FOREIGN KEY (changed_by)
        REFERENCES app_user (id) ON DELETE RESTRICT,
    -- O fluxo não tem ciclos: cada status é alcançado no máximo uma vez por OS.
    -- Também serve de índice para buscar o histórico de uma OS.
    CONSTRAINT uq_service_order_status_history UNIQUE (service_order_id, to_status),
    CONSTRAINT ck_service_order_status_history_from_status CHECK (from_status IN (
        'RECEIVED', 'IN_DIAGNOSIS', 'AWAITING_APPROVAL', 'IN_PROGRESS', 'FINISHED', 'DELIVERED'
    )),
    CONSTRAINT ck_service_order_status_history_to_status CHECK (to_status IN (
        'RECEIVED', 'IN_DIAGNOSIS', 'AWAITING_APPROVAL', 'IN_PROGRESS', 'FINISHED', 'DELIVERED'
    )),
    CONSTRAINT ck_service_order_status_history_initial
        CHECK ((from_status IS NULL) = (to_status = 'RECEIVED'))
);
