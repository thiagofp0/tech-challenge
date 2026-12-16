# ADR-0018: Paginação das listagens com tipos próprios do core

- **Status:** Aceita
- **Data:** 2026-12-16
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md), [ADR-0011](0011-padrao-de-erros-da-api.md), [ADR-0016](0016-applications-e-services-no-core.md), [ADR-0017](0017-command-objects.md), issue #21 (CRUD de peças e insumos)

## Contexto

Os modelos de leitura do Event Storming ("Listagem de peças cadastradas", "Tela de
listagem de clientes", "Tela de listagem de OS Recebidas") e os CRUDs do desafio
precisam de listagens. Devolver todos os registros de uma vez cresce sem limite com
o uso. A consulta passa pelo core (controller → Application → Service → repositório,
[ADR-0016](0016-applications-e-services-no-core.md)), então o port do core precisa
dizer "só esta fatia". O core não pode depender do Spring
([ADR-0002](0002-arquitetura-hexagonal.md)), o que exclui `Pageable`/`Page` do Spring
Data. Paginação também não é conceito do negócio: ninguém na oficina fala em "página
3 de peças".

## Opções consideradas

1. **Sem paginação**: simples, mas cada listagem carrega a tabela inteira.
2. **Paginação só na infraestrutura**: o port devolveria tudo e a infra cortaria em
   memória (mesmo problema da opção 1), ou o controller chamaria o repositório direto,
   furando a ADR-0016.
3. **`Pageable`/`Page` do Spring Data no core**: pronto, mas viola a ADR-0002.
4. **Tipos próprios no core, fora dos conceitos de negócio**: `Pagination` (a página
   pedida) e `Page<T>` (o resultado), em `core/domain/base/query/pagination`.

## Decisão

Adotaremos a **opção 4**.

- `Pagination(page, size)`: página a partir de 0; tamanho de 1 a `MAX_SIZE` (100), com
  padrão `DEFAULT_SIZE` (20). Valida a si mesma e lança `DomainException`.
- `Page<T>(items, pagination, totalItems)`: itens imutáveis da página, a página pedida
  e o total de itens de todas as páginas, com `totalPages()` e `map()`.
- Os dois ficam em `core/domain/base/query/pagination`, e não em `valueobjects`:
  `entities`, `valueobjects` e `enums` guardam só conceitos da linguagem ubíqua, e
  `base` guarda os mecanismos de suporte (regra registrada no `CLAUDE.md`).
- O comando de listagem (ex.: `SearchInventoryItemsCommand`) recebe a `Pagination`; o
  port devolve uma `Page`. A infraestrutura traduz para `LIMIT`/`OFFSET` mais um
  `count` dos mesmos filtros, para o total continuar certo numa página além do fim.
- Contrato da API: parâmetros `page` (padrão 0) e `size` (padrão 20, máximo 100), e a
  resposta `PageResponse` com `items`, `page`, `size`, `totalItems` e `totalPages`.
  Valores fora dos limites respondem 400 ([ADR-0011](0011-padrao-de-erros-da-api.md)).
- Toda listagem tem uma ordem estável, terminando no id, para a mesma página trazer os
  mesmos itens entre uma chamada e outra.

## Consequências

- **Positivas:** listagens com custo limitado; o core continua sem Spring; os mesmos
  tipos e o mesmo contrato servem a todas as listagens (`PageMapper`, `PageResponse`).
- **Negativas / trade-offs:** paginação por `OFFSET` fica mais lenta em páginas muito
  distantes e pode pular ou repetir itens se houver gravações entre duas chamadas.
  Para os volumes de uma oficina isso é aceitável; paginação por cursor fica para se
  algum dia for necessária. Cada listagem faz duas consultas (página e total).
- **Ações decorrentes:** as próximas listagens (clientes, veículos, serviços, OS) usam
  `Pagination`, `Page`, `PageResponse` e `PageMapper`.

## Referências

- Issue #21: `SearchInventoryItemsCommand`, `JdbcInventoryItemRepositoryImpl.search`,
  `GET /inventory-items`.
- [CLAUDE.md](../../CLAUDE.md), regra "Business concepts vs. support mechanisms".
