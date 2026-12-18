-- Tela de listagem de clientes, com filtros opcionais (nulo = sem filtro).
-- O documento é exato (tipo e número juntos); :namePattern já vem com os curingas de
-- LIKE escapados por '\'.
SELECT id, name, document_type, document_number, email, phone, version
FROM customer
WHERE (CAST(:documentType AS VARCHAR) IS NULL
       OR (document_type = CAST(:documentType AS VARCHAR)
           AND document_number = CAST(:documentNumber AS VARCHAR)))
  AND (CAST(:namePattern AS VARCHAR) IS NULL OR lower(name) LIKE lower(CAST(:namePattern AS VARCHAR)) ESCAPE '\')
ORDER BY lower(name), id
LIMIT :limit OFFSET :offset
