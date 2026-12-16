-- Funcionário pelo login, para a autenticação (issue #15). A tabela app_user guarda
-- o Employee do domínio (ver docs/modelo-de-dados.md, tabela 10).
SELECT id, username, password_hash, name, role, active
FROM app_user
WHERE username = :username
