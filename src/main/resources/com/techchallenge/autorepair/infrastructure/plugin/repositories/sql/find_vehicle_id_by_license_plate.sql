-- Unicidade da placa no sistema todo, como em uq_vehicle_license_plate
SELECT id
FROM vehicle
WHERE license_plate = :licensePlate
