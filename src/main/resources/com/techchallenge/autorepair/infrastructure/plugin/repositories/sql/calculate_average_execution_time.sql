-- Tempo médio de execução (issue #46) das OS cuja execução terminou no período, em segundos.
-- As OS em execução e as com orçamento reprovado não têm execution_finished_at e ficam de fora.
-- :startsAt faz parte do período e :endsBefore não; nulos deixam o período aberto daquele lado.
-- Sem nenhuma OS, a média é nula e a quantidade é zero.
SELECT CAST(ROUND(AVG(EXTRACT(EPOCH FROM (execution_finished_at - execution_started_at)))) AS BIGINT) AS average_seconds,
       COUNT(*) AS service_order_count
FROM service_order
WHERE execution_finished_at IS NOT NULL
  AND (CAST(:startsAt AS TIMESTAMPTZ) IS NULL OR execution_finished_at >= CAST(:startsAt AS TIMESTAMPTZ))
  AND (CAST(:endsBefore AS TIMESTAMPTZ) IS NULL OR execution_finished_at < CAST(:endsBefore AS TIMESTAMPTZ))
