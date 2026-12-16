-- Lock otimista: só atualiza se a versão ainda é a que foi lida
UPDATE repair_job
SET name        = :name,
    description = :description,
    price       = :price,
    active      = :active,
    updated_at  = now(),
    version     = version + 1
WHERE id = :id
  AND version = :version
