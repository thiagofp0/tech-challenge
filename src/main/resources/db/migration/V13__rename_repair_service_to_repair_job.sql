-- Serviço do catálogo passa a se chamar repair_job, como a entidade RepairJob do código
-- (issue #20; o nome RepairService geraria RepairServiceService). Ver
-- docs/modelo-de-dados.md, tabela 3. Renomear preserva os dados, as FKs e os índices.

ALTER TABLE repair_service RENAME TO repair_job;
ALTER TABLE repair_job RENAME CONSTRAINT pk_repair_service TO pk_repair_job;
ALTER TABLE repair_job RENAME CONSTRAINT ck_repair_service_price TO ck_repair_job_price;

-- Nome do serviço único sem diferenciar maiúsculas, como o da peça/insumo (V12). A
-- RepairJobApplication confere a regra antes de gravar; o índice garante a unicidade
-- quando duas requisições gravam o mesmo nome ao mesmo tempo.
ALTER TABLE repair_job DROP CONSTRAINT uq_repair_service_name;
CREATE UNIQUE INDEX uq_repair_job_name ON repair_job (lower(name));

-- Referência da OS ao serviço do catálogo
ALTER TABLE service_order_service RENAME COLUMN repair_service_id TO repair_job_id;
ALTER TABLE service_order_service
    RENAME CONSTRAINT fk_service_order_service_repair_service TO fk_service_order_service_repair_job;
ALTER INDEX ix_service_order_service_repair_service_id RENAME TO ix_service_order_service_repair_job_id;
