-- Ordem de serviço, raiz do agregado ServiceOrder
-- (ver docs/modelo-de-dados.md, tabela 5, e ADR-0006)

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

-- Fila de OS recebidas
CREATE INDEX ix_service_order_status ON service_order (status);
-- Consulta de status pelo cliente
CREATE INDEX ix_service_order_vehicle_id ON service_order (vehicle_id);
CREATE INDEX ix_service_order_customer_id ON service_order (customer_id);
-- OS de cada mecânico
CREATE INDEX ix_service_order_mechanic_id ON service_order (mechanic_id);
