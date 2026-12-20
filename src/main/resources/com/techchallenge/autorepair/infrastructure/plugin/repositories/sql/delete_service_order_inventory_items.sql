-- As peças/insumos da OS são regravados a cada save, como os filhos de um agregado no Spring Data JDBC
DELETE FROM service_order_inventory_item
WHERE service_order_id = :serviceOrderId
