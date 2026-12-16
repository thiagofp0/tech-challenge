-- O item aparece em alguma OS, em qualquer situação (reservado, utilizado ou liberado)
SELECT EXISTS (
    SELECT 1
    FROM service_order_inventory_item
    WHERE inventory_item_id = :inventoryItemId
)
