-- Histórico de status da OS (entidade interna ServiceOrderStatusChange). O agregado guarda
-- as linhas na ordem do fluxo; a ordem aqui é só para a leitura ser estável.
SELECT id, from_status, to_status, changed_at, changed_by
FROM service_order_status_history
WHERE service_order_id = :serviceOrderId
ORDER BY changed_at, id
