# ADR-0003: Spring Data JDBC para persistência

- **Status:** Aceita
- **Data:** 2026-12-03
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md), [ADR-0004](0004-postgresql.md), [ADR-0009](0009-reserva-e-baixa-de-estoque.md)

## Contexto

O modelo de domínio é organizado em agregados, conforme o Event Storming:

- `ServiceOrder` é dona dos serviços, das peças/insumos e do `Quote`;
- `Vehicle` pertence a um `Customer`;
- `ServiceOrder` usa itens de `InventoryItem`.

Pela arquitetura hexagonal ([ADR-0002](0002-arquitetura-hexagonal.md)), o `core`
não pode depender de framework: o domínio não leva anotações de persistência, e a
persistência fica atrás de portas, com modelos próprios em
`infrastructure/dto/database`, conversão em `infrastructure/mappers` e implementação
em `infrastructure/plugin/repositories`. O esquema do banco é versionado com Flyway.

O desafio exige tratamento adequado de transações nos fluxos principais, como
"muda status + gera orçamento" e "utiliza peça + baixa estoque".

## Opções consideradas

1. **Spring Data JPA (Hibernate)**: muito difundido e com muitos recursos. Sua
   maior vantagem é anotar o próprio domínio, o que a arquitetura hexagonal proíbe
   aqui; sobra a complexidade (lazy loading, `LazyInitializationException`, dirty
   checking, flush automático, cache de primeiro nível) sem o benefício principal.
   Também facilita criar relações bidirecionais (`Customer` ↔ `Vehicle` ↔
   `ServiceOrder`) que atravessam fronteiras de agregado sem ninguém perceber.
2. **Spring Data JDBC**: segue o modelo de agregados do DDD (um repositório por
   raiz, agregado salvo e carregado inteiro, referências a outros agregados só por
   id), com comportamento previsível e sem mágica de ORM.
3. **JdbcTemplate / SQL puro**: controle total, porém com muito código repetitivo
   para CRUD.

## Decisão

Usaremos **Spring Data JDBC**, com o esquema criado e evoluído exclusivamente por
migrations Flyway em `src/main/resources/db/migration`.

- **Um repositório por raiz de agregado.** Entidades internas (serviços, peças e
  orçamento da OS) são gravadas e carregadas junto com a raiz.
- **Referências entre agregados só por id** (`AggregateReference`): `Vehicle` aponta
  para `Customer`, e `ServiceOrder` aponta para `Customer`, `Vehicle` e
  `InventoryItem`, sempre pelo id.
- **Gravação explícita:** o `save()` grava quando é chamado, sem flush automático;
  as transações dos fluxos principais ficam delimitadas nos casos de uso.
- **O Flyway é a única fonte do esquema**; não há geração automática de tabelas.
- **SQL direto onde for mais simples**, com `@Query` / `@Modifying`, por exemplo:
  - reserva de estoque sem condição de corrida, com um `UPDATE` atômico:

    ```sql
    UPDATE inventory_item SET reserved_quantity = reserved_quantity + :qty
    WHERE id = :id AND on_hand_quantity - reserved_quantity >= :qty
    ```

    Se nenhuma linha for afetada, falta estoque disponível (alternativa: lock
    otimista com `@Version`, também suportado). **Substituído** (issue #45, 2026-12-27):
    foi adotada a alternativa, o lock otimista pela coluna `version`
    ([ADR-0009](0009-reserva-e-baixa-de-estoque.md));
  - tempo médio de execução com `AVG(finished_at - started_at)` numa `@Query`;
  - listagens (read models) com consultas de projeção, sem carregar o agregado
    inteiro.

## Consequências

- **Positivas:** os agregados do Event Storming viram diretamente a unidade de
  persistência; as fronteiras entre agregados não são atravessadas por acidente;
  comportamento previsível, o que facilita demonstrar o tratamento de transações;
  o esquema fica explícito nas migrations.
- **Negativas / trade-offs:**
  - ao salvar a `ServiceOrder`, o Spring Data JDBC apaga e reinsere as coleções
    filhas (serviços e peças); para uma OS com poucas dezenas de itens, sem impacto
    prático;
  - sem lazy loading, a raiz sempre vem com todos os filhos, então os agregados
    precisam ser pequenos (o que já é boa prática em DDD);
  - menos material de referência e menos familiaridade no mercado do que o JPA.
- **Quando o JPA seria melhor:** se o time dominasse JPA e não tivesse experiência
  com JDBC, ou se o domínio tivesse grafos de objetos com navegação complexa. Nenhum
  dos dois casos se aplica a este projeto.
- **Ações decorrentes:** usar a justificativa desta ADR na seção de persistência do
  README.

## Referências

- Documentação do Spring Data JDBC: <https://docs.spring.io/spring-data/relational/reference/jdbc.html>.
- Jens Schauder, *Spring Data JDBC, References, and Aggregates* (blog do Spring, 2018).
