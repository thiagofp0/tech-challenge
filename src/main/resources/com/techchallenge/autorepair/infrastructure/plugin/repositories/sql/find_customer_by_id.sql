SELECT id, name, document_type, document_number, email, phone, version
FROM customer
WHERE id = :id
