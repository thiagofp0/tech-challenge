-- Lock otimista: só atualiza se a versão ainda é a que foi lida
UPDATE customer
SET name            = :name,
    document_type   = :documentType,
    document_number = :documentNumber,
    email           = :email,
    phone           = :phone,
    updated_at      = now(),
    version         = version + 1
WHERE id = :id
  AND version = :version
