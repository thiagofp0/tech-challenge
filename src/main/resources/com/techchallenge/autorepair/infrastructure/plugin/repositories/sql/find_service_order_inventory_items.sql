-- Peças/insumos da OS (entidade interna ServiceOrderInventoryItem)
SELECT id, inventory_item_id, item_name, unit_price, reserved_quantity, used_quantity, usage_status, added_at,
       resolved_at
FROM service_order_inventory_item
WHERE service_order_id = :serviceOrderId
ORDER BY added_at, id
