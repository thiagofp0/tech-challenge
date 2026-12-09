-- Valores em dinheiro passam a ter 3 casas decimais, como o value object Money
-- (ver docs/modelo-de-dados.md e ADR-0015). A moeda ainda não é persistida: por
-- enquanto todos os valores gravados estão em reais (BRL).

ALTER TABLE repair_service
    ALTER COLUMN price TYPE NUMERIC(10,3);

ALTER TABLE inventory_item
    ALTER COLUMN unit_price TYPE NUMERIC(10,3);

ALTER TABLE service_order_service
    ALTER COLUMN unit_price TYPE NUMERIC(10,3);

ALTER TABLE service_order_inventory_item
    ALTER COLUMN unit_price TYPE NUMERIC(10,3);

ALTER TABLE quote
    ALTER COLUMN services_total TYPE NUMERIC(10,3),
    ALTER COLUMN parts_total    TYPE NUMERIC(10,3),
    ALTER COLUMN total_amount   TYPE NUMERIC(10,3);
