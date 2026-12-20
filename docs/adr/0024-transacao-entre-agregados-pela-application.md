# ADR-0024: Transação entre agregados coordenada pela Application

- **Status:** Aceita
- **Data:** 2026-12-20
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md) (core sem Spring), [ADR-0003](0003-spring-data-jdbc.md) (transações delimitadas nos casos de uso), [ADR-0009](0009-reserva-e-baixa-de-estoque.md) (reserva e baixa de estoque), [ADR-0016](0016-applications-e-services-no-core.md), issue #28 (inclusão de peças na OS), issue #38 (tratamento transacional)

## Contexto

Cada repositório grava o seu agregado inteiro numa transação própria. Isso basta quando
um comando muda um agregado só. A inclusão de peça/insumo na OS (issue #28), porém,
muda dois agregados ao mesmo tempo:

- a `ServiceOrder`, que ganha a linha da peça/insumo reservada;
- o `InventoryItem`, cuja quantidade reservada aumenta.

Se só uma das duas gravações valesse, o disponível do estoque ficaria errado. O desafio
exige tratamento transacional nesses fluxos, como a utilização com a baixa de estoque e
a mudança de status com a geração do orçamento. O `CLAUDE.md` diz que, nesses casos, a
Application coordena os dois agregados numa só transação. Só que as Applications não têm
Spring (ADR-0002) e não podem usar `@Transactional`.

## Opções consideradas

1. **Port de transação no core**: uma interface `TransactionService` em
   `core/services`, implementada na infraestrutura com o `TransactionTemplate`. A
   Application delimita a transação e, dentro dela, chama os Services de cada agregado.
   A coordenação fica visível no caso de uso, e o mesmo port serve a qualquer fluxo.
2. **Método transacional num Service** (ex.:
   `ServiceOrderService.saveWithReservation(order, item)`, com `@Transactional` na
   implementação): é simples, mas a fronteira da transação fica escondida na
   infraestrutura, e cada fluxo entre agregados exige um método novo.
3. **Consistência eventual com eventos de domínio**: desacopla os agregados, mas não
   atende à atomicidade pedida pelo desafio e depende da issue #39, que ainda não foi
   feita.

## Decisão

Adotaremos a opção 1.

- `TransactionService.inTransaction(Supplier<T>)` executa o trabalho numa transação e
  devolve o resultado. Uma exceção desfaz tudo e chega sem alteração a quem chamou, e
  daí ao `GlobalExceptionHandler`.
- A implementação, `TransactionServiceImpl` (`infrastructure/plugin/services`), usa o
  `TransactionTemplate`. Os `@Transactional` dos repositórios participam da transação
  aberta por ele.
- A Application confere todas as regras **antes** de abrir a transação e só grava dentro
  dela. Os dados são lidos antes, e a consistência entre a leitura e a gravação vem do
  lock otimista de cada agregado: se outra operação mudou a OS ou o item nesse
  meio-tempo, a gravação é recusada (409) e a transação inteira é desfeita.
- O port só é usado quando o comando grava mais de um agregado. Um agregado por
  transação continua sendo o caso normal.

## Consequências

- **Positivas:** a coordenação entre agregados fica no caso de uso, junto das regras, e
  pode ser testada com o port mockado. A issue #38 e os próximos fluxos (utilização com
  baixa de estoque, liberação das reservas no orçamento reprovado) reaproveitam o mesmo
  mecanismo.
- **Negativas / trade-offs:** o core passa a saber que existe uma transação, embora não
  saiba como ela é feita. Uma Application que esquece de usar o port grava os agregados
  em transações separadas; a revisão e os testes da Application precisam conferir isso.
- **Ações decorrentes:** `ServiceOrderApplication.addInventoryItem` grava a OS e o item
  dentro de `inTransaction`. O `CLAUDE.md` aponta para esta ADR na regra de transações.

## Referências

- [CLAUDE.md](../../CLAUDE.md): seção "Domain-Driven Design", item "Transactions".
- [ADR-0009](0009-reserva-e-baixa-de-estoque.md): reserva, utilização e liberação de estoque.
