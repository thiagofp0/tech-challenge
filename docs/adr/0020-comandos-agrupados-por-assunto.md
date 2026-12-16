# ADR-0020: Command Objects agrupados em subpastas por assunto

- **Status:** Aceita
- **Data:** 2026-12-16
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md) (exceção), [ADR-0017](0017-command-objects.md), [ADR-0019](0019-entidades-sem-operacoes.md), issue #21 (CRUD de peças e insumos)

## Contexto

A [ADR-0002](0002-arquitetura-hexagonal.md) divide o código só por camada, sem
subpastas por contexto. Pela [ADR-0017](0017-command-objects.md), toda Application
recebe um Command Object, e cada comando de negócio do board vira uma classe em
`core/domain/commands`. Só o CRUD de peças e insumos (issue #21) criou seis comandos.
Com clientes, veículos, serviços e o fluxo da OS, a pasta passa de 30 arquivos.

Os comandos de um mesmo assunto também compartilham regras de entrada (id
obrigatório, nome com até 120 caracteres). Numa pasta plana, a classe que reúne essas
regras fica visível a todos os comandos, de qualquer assunto.

## Opções consideradas

1. **Pasta plana (ADR-0002 sem exceção)**: coerente com as outras pastas, mas difícil
   de navegar com dezenas de comandos, e as regras compartilhadas de um assunto ficam
   expostas aos demais.
2. **Subpastas por assunto em todas as camadas**: coerente, mas reorganiza o projeto
   inteiro e revoga a ADR-0002 sem que as outras pastas tenham o mesmo problema.
3. **Subpastas por assunto só em `commands`**: resolve a pasta que mais cresce, ao
   custo de uma exceção documentada.

## Decisão

Adotaremos a **opção 3**. Os Command Objects ficam em
`core/domain/commands/<assunto>`, com o assunto em minúsculas e sem separador, como
nos pacotes Java: `commands/inventoryitem`, `commands/employee` e, depois,
`commands/customer`, `commands/vehicle`, `commands/repairservice` e
`commands/serviceorder`.

- O assunto é o agregado do comando (ou o `Employee`, no login).
- As regras de entrada repetidas pelos comandos de um assunto podem ficar numa classe
  visível só dentro do pacote (ex.: `InventoryItemCommandRules`). Ela olha só os
  valores recebidos, nunca dados gravados ([ADR-0019](0019-entidades-sem-operacoes.md)).
- A exceção vale **só** para `commands`. As demais pastas continuam divididas apenas
  por camada, como manda a [ADR-0002](0002-arquitetura-hexagonal.md).

## Consequências

- **Positivas:** os comandos de um assunto ficam juntos e fáceis de achar; as regras
  compartilhadas de um assunto ficam encapsuladas no pacote dele.
- **Negativas / trade-offs:** `commands` passa a ser organizada de forma diferente das
  outras pastas, e quem chega ao projeto precisa conhecer a exceção.
- **Ações decorrentes:** `AuthenticateEmployeeCommand` foi movido para
  `commands/employee`; `CLAUDE.md`, o checklist do `/open-pr` e as notas das ADRs
  0002 e 0017 foram atualizados. Se outra pasta crescer da mesma forma, a questão volta
  a ser discutida numa nova ADR, em vez de abrir novas exceções.

## Referências

- [CLAUDE.md](../../CLAUDE.md), seção "Architecture".
- Issue #21: comandos de `InventoryItem`.
