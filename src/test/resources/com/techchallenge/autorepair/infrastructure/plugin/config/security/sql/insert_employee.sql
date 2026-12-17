-- Funcionário de teste para obter um token real no login (ApiSecurityIntegrationTest)
INSERT INTO app_user (id, username, password_hash, name, role, active)
VALUES (:id, :username, :passwordHash, :name, :role, :active)
