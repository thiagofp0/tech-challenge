# ADR-0019: Entidades imutáveis e sem operações; regras de transição na Application

- **Status:** Aceita
- **Data:** 2026-12-16
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0012](0012-domain-driven-design.md) (revista em parte), [ADR-0016](0016-applications-e-services-no-core.md), [ADR-0017](0017-command-objects.md), issue #21 (CRUD de peças e insumos)

## Contexto

A [ADR-0012](0012-domain-driven-design.md) previa que os agregados tivessem métodos
nomeados pelo comando de negócio (`inventoryItem.reserve(qty)`,
`serviceOrder.startDiagnosis()`), que verificam as regras de transição e alteram o
próprio estado. Depois, a [ADR-0016](0016-applications-e-services-no-core.md) levou
para a Application as regras que dependem de contexto, e a
[ADR-0017](0017-command-objects.md) fez do Command Object a entrada validada das
Applications.

Com isso, uma operação ficava dividida em quatro lugares: o Command (entrada), a
Application (contexto), o Service (técnica) e o método da entidade (transição). Ao
implementar o `InventoryItem` (issue #21), ficou claro que a fronteira entre a
regra "da entidade" e a regra "da Application" não era evidente: "a unidade de
medida só muda sem saldo", por exemplo, depende dos dados gravados do item, que só a
Application obtém pelo Service.

## Opções consideradas

1. **Operações na entidade (ADR-0012 original)**: a regra de transição fica num só
   lugar e é reaproveitada por quem chama o método. Mas a regra de um comando fica
   repartida entre a Application e a entidade, e a entidade precisa ser mutável.
2. **Entidade imutável, com as transições na Application**: a entidade só garante
   que toda instância é válida; a Application aplica a regra e cria uma nova
   instância com o estado resultante. Mas uma regra usada por mais de um caso de uso
   precisa de um dono explícito, para não ser copiada.
3. **Entidade sem validação (anêmica)**: simples, mas estados inválidos passam a ser
   representáveis. Descartada.

## Decisão

Adotaremos a **opção 2**. A fronteira entre as peças é "de onde vem a informação
que a regra precisa":

| Peça | Responsabilidade |
|---|---|
| **Command Object** | valida só o que está no pedido: obrigatoriedade, formato, tamanho, enums, value objects. Nada que dependa de dados gravados. |
| **Application** | pede os dados atuais ao Service e aplica as regras de negócio: transições (ex.: a unidade só muda sem saldo) e contexto (existência, unicidade, estado de outro objeto). Cria a **nova instância** com o estado resultante e manda o Service persisti-la. |
| **Service** | faz as operações técnicas (banco, e-mail, tokens), sem regra de negócio. |
| **Entidade** | é imutável (campos `final`, sem setters e sem métodos de operação). O construtor ou a fábrica garante que a instância é válida: dados obrigatórios, tamanhos e invariantes do próprio estado (ex.: reservada ≤ em mãos). Pode ter a fábrica do estado inicial (`InventoryItem.register(...)`) e utilitários de leitura do próprio estado (`getAvailableQuantity()`, `hasReservations()`). |

Detalhes:

- Como a Application monta o estado novo pelo construtor, um erro de cálculo na
  Application não deixa a entidade inválida: o construtor recusa.
- Uma regra de transição usada por mais de um caso de uso (ex.: "só reserva se
  houver disponível", usada pela OS na issue #28) tem como dona a Application do
  assunto. As outras Applications a reutilizam, sem copiá-la.
- Os nomes do negócio continuam valendo: Applications e Commands têm o nome do
  comando do board (`InventoryItemApplication.addStock(AddStockCommand)`), nunca
  verbos de CRUD.
- As entidades internas de um agregado (serviços, peças e orçamento da OS) só existem
  dentro da raiz, cujo construtor valida o agregado inteiro.

Esta ADR substitui, na [ADR-0012](0012-domain-driven-design.md), a regra de que as
regras de negócio e as transições ficam nos métodos do agregado. O restante da
ADR-0012 (linguagem ubíqua, agregados, value objects, eventos e políticas, modelo
de domínio separado) continua valendo.

## Consequências

- **Positivas:** cada regra tem um lugar previsível (precisa de dado gravado →
  Application; só do pedido → Command; validade do estado → construtor); entidades
  imutáveis são seguras de compartilhar e simples de testar; as Applications
  concentram as regras e são testadas com os Services mockados.
- **Negativas / trade-offs:** a Application monta a instância nova repetindo os
  campos que não mudam; regras compartilhadas exigem disciplina para ter um único
  dono; o código se afasta do DDD tático "clássico" (Evans/Vernon), em que o
  agregado tem o comportamento.
- **Ações decorrentes:**
  - `CLAUDE.md` (seção "Domain-Driven Design") e o checklist do `/start-issue`
    atualizados: entidade com operação ou mutável passa a ser desvio;
  - os testes de transição ficam nos testes das Applications;
  - os agregados futuros (`Customer`, `Vehicle`, `ServiceOrder`) seguem este modelo.

## Referências

- [CLAUDE.md](../../CLAUDE.md), seção "Domain-Driven Design".
- Issue #21: `InventoryItem` e `InventoryItemApplication`.
