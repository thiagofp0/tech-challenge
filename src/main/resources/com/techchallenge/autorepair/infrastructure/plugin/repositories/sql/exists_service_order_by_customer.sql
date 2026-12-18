-- O cliente aparece em alguma OS, em qualquer status
SELECT EXISTS (
    SELECT 1
    FROM service_order
    WHERE customer_id = :customerId
)
