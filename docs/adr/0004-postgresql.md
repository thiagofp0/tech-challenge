# ADR-0004: PostgreSQL como banco de dados

- **Status:** Aceita
- **Data:** 2026-12-03
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0003](0003-spring-data-jdbc.md)

## Contexto

O desafio exige justificar no README a escolha do banco de dados. Os dados do
domínio são fortemente relacionais (cliente → veículos → ordens de serviço → itens
e orçamento; estoque referenciado pelas OS), e os fluxos principais exigem
transações consistentes: mudança de status junto com a geração do orçamento, e uso
de peça junto com a baixa no estoque. Também é preciso calcular métricas sobre os
dados, como o tempo médio de execução dos serviços. A aplicação roda em Docker,
com `docker-compose`.

## Opções consideradas

1. **PostgreSQL**: relacional, transações ACID, restrições de integridade
   (chaves estrangeiras, `CHECK`, `UNIQUE`), boas funções de data/hora para as
   métricas, código aberto, imagem Docker oficial, suporte de primeira classe no
   Flyway e no Spring.
2. **MySQL/MariaDB**: também relacional e adequado, sem vantagem clara para este
   caso.
3. **MongoDB (documentos)**: a OS caberia bem num documento, mas as relações entre
   cliente, veículo, OS e estoque e as transações que cruzam OS e estoque ficam
   mais difíceis de garantir.
4. **H2 em memória**: prático para testes, mas não serve para produção e se
   comporta diferente do banco real.

## Decisão

Usaremos **PostgreSQL**, executado via `docker-compose` (localmente o
`spring-boot-docker-compose` sobe o serviço no `spring-boot:run`). As regras de
integridade que puderem ser expressas no banco (chaves estrangeiras, unicidade de
CPF/CNPJ e de placa, quantidades não negativas) também serão declaradas nas
migrations, como segunda barreira além das validações do domínio.

## Consequências

- **Positivas:** transações ACID para os fluxos críticos; integridade garantida
  também no banco; consultas agregadas simples para as métricas; o mesmo banco do
  desenvolvimento à entrega.
- **Negativas / trade-offs:** exige um contêiner rodando para desenvolver e para
  os testes de integração; mudanças de esquema exigem migration.
- **Ações decorrentes:** ~~configurar o serviço do PostgreSQL no `docker-compose.yml`~~
  (feito em 2026-12-03, PostgreSQL 18); usar Testcontainers (ou o próprio Docker Compose) nos testes de integração em vez
  de H2; copiar a justificativa desta ADR para o README.

## Referências

- [Fase 1 - Tech Challenge](../ddd/Fase%201%20-%20Tech%20Challenge.pdf): requisito de justificar o banco.
- Documentação do PostgreSQL: <https://www.postgresql.org/docs/>.
