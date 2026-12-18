-- Unicidade do documento: tipo e número, como em uq_customer_document
SELECT id
FROM customer
WHERE document_type = :documentType
  AND document_number = :documentNumber
