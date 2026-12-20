-- Inativa um serviço do catálogo (o que acontece ao excluir um serviço já usado em alguma OS)
UPDATE repair_job
SET active = false
WHERE id = :id
