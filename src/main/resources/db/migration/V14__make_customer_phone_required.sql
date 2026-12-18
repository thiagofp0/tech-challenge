-- Telefone do cliente obrigatório (issue #18; ver docs/modelo-de-dados.md, tabela 1).
-- Guardado só com os dígitos (value object PhoneNumber): DDD e número, com ou sem o
-- código do país 55. O CRUD de clientes chega junto com esta migration, então não há
-- clientes cadastrados sem telefone a corrigir.

ALTER TABLE customer ALTER COLUMN phone SET NOT NULL;
