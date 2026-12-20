INSERT INTO service_order_inventory_item (id, service_order_id, inventory_item_id, item_name, unit_price,
                                          reserved_quantity, used_quantity, usage_status, added_at, resolved_at)
VALUES (:id, :serviceOrderId, :inventoryItemId, :itemName, :unitPrice, :reservedQuantity, :usedQuantity,
        :usageStatus, :addedAt, :resolvedAt)
