-- Peça/insumo na OS inserida direto, para os testes de "o item aparece em alguma OS".
-- A situação vem do enum InventoryItemUsageStatus como parâmetro.
INSERT INTO service_order_inventory_item (id, service_order_id, inventory_item_id, item_name, unit_price,
                                          reserved_quantity, usage_status, added_at)
VALUES (:id, :serviceOrderId, :inventoryItemId, :itemName, :unitPrice, :reservedQuantity, :usageStatus, now())
