-- Lock otimista: só atualiza se a versão ainda é a que foi lida.
-- Cliente, veículo e abertura não mudam depois que a OS é iniciada.
UPDATE service_order
SET mechanic_id           = :mechanicId,
    status                = :status,
    notes                 = :notes,
    diagnosis_started_at  = :diagnosisStartedAt,
    diagnosis_finished_at = :diagnosisFinishedAt,
    execution_started_at  = :executionStartedAt,
    execution_finished_at = :executionFinishedAt,
    finished_at           = :finishedAt,
    delivered_at          = :deliveredAt,
    updated_at            = now(),
    version               = version + 1
WHERE id = :id
  AND version = :version
