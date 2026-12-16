-- Lock otimista: só exclui se a versão ainda é a que foi lida
DELETE FROM repair_job
WHERE id = :id
  AND version = :version
