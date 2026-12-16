-- Funcionário de teste para o login (AuthControllerIntegrationTest)
INSERT INTO app_user (id, username, password_hash, name, role, active)
VALUES (:id, :username, :passwordHash, :name, :role, :active)
