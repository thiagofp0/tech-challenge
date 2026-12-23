-- Grava uma transição do histórico de status da OS. O histórico só cresce: as linhas já
-- gravadas nunca são apagadas nem regravadas, então a que já existe (o mesmo status novo
-- na mesma OS, uq_service_order_status_history) é mantida como está.
INSERT INTO service_order_status_history (id, service_order_id, from_status, to_status, changed_at, changed_by)
VALUES (:id, :serviceOrderId, :fromStatus, :toStatus, :changedAt, :changedBy)
ON CONFLICT (service_order_id, to_status) DO NOTHING
