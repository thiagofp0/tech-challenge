-- Peça/insumo mínima, com nome aleatório (único sem diferenciar maiúsculas)
INSERT INTO inventory_item (id, name, type, unit_of_measure, unit_price, version)
VALUES (:id, :name, :type, :unitOfMeasure, 10, 0)
