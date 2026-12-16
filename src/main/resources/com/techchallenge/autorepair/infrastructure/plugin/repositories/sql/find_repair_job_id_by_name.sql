-- Usa o índice único uq_repair_job_name (V13); considera também os serviços inativos
SELECT id
FROM repair_job
WHERE lower(name) = lower(:name)
