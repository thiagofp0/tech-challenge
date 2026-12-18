-- O cliente tem algum veículo cadastrado
SELECT EXISTS (
    SELECT 1
    FROM vehicle
    WHERE customer_id = :customerId
)
