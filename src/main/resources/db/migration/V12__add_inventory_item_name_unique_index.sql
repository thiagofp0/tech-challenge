-- Nome da peça/insumo único, sem diferenciar maiúsculas (issue #21; ver
-- docs/modelo-de-dados.md, tabela 4). A InventoryItemApplication confere a regra antes
-- de gravar; o índice garante a unicidade quando duas requisições gravam o mesmo nome
-- ao mesmo tempo. O domínio grava o nome sem espaços nas pontas.

CREATE UNIQUE INDEX uq_inventory_item_name ON inventory_item (lower(name));
