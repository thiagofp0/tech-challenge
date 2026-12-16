-- Total da listagem do catálogo de serviços, com os mesmos filtros de search_repair_jobs.sql
SELECT count(*)
FROM repair_job
WHERE (CAST(:active AS BOOLEAN) IS NULL OR active = CAST(:active AS BOOLEAN))
  AND (CAST(:namePattern AS VARCHAR) IS NULL OR lower(name) LIKE lower(CAST(:namePattern AS VARCHAR)) ESCAPE '\')
