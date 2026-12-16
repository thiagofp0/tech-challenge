INSERT INTO inventory_item (id, name, description, type, unit_of_measure, unit_price, on_hand_quantity,
                            reserved_quantity, version)
VALUES (:id, :name, :description, :type, :unitOfMeasure, :unitPrice, :onHandQuantity, :reservedQuantity, 0)
