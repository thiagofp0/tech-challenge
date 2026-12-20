SELECT id, customer_id, vehicle_id, mechanic_id, status, notes, opened_at, diagnosis_started_at,
       diagnosis_finished_at, execution_started_at, execution_finished_at, finished_at, delivered_at, version
FROM service_order
WHERE id = :id
