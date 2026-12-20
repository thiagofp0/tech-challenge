-- Funcionário mínimo (ex.: o mecânico responsável pela OS); o papel vem do enum EmployeeRole
INSERT INTO app_user (id, username, password_hash, name, role)
VALUES (:id, :username, 'not-a-real-hash', 'Funcionário de teste', :role)
