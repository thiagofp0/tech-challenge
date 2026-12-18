-- Cliente atendido na OS (o cliente guardado nela, não o dono atual do veículo)
SELECT customer_id
FROM service_order
WHERE id = :id
