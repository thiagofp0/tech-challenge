-- Total da listagem de clientes, com os mesmos filtros de search_customers.sql
SELECT count(*)
FROM customer
WHERE (CAST(:documentType AS VARCHAR) IS NULL
       OR (document_type = CAST(:documentType AS VARCHAR)
           AND document_number = CAST(:documentNumber AS VARCHAR)))
  AND (CAST(:namePattern AS VARCHAR) IS NULL OR lower(name) LIKE lower(CAST(:namePattern AS VARCHAR)) ESCAPE '\')
