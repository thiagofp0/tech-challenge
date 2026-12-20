-- Um veículo tem no máximo uma OS em aberto (não entregue), issue #25
-- (ver docs/modelo-de-dados.md, tabela 5). A ServiceOrderApplication confere a regra
-- antes de abrir a OS; este índice a garante quando duas aberturas chegam ao mesmo tempo.

CREATE UNIQUE INDEX uq_service_order_open_vehicle
    ON service_order (vehicle_id)
    WHERE status <> 'DELIVERED';
