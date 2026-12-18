SELECT id, customer_id, license_plate, brand, model, model_year, version
FROM vehicle
WHERE id = :id
