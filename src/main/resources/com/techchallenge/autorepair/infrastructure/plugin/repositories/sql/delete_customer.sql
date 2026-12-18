-- Lock otimista: só exclui se a versão ainda é a que foi lida
DELETE FROM customer
WHERE id = :id
  AND version = :version
