SELECT id, name, description, type, unit_of_measure, unit_price, on_hand_quantity, reserved_quantity, version
FROM inventory_item
WHERE id = :id
