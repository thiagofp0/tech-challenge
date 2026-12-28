# ADR-0009: Estoque com quantidade em mãos e reservada

- **Status:** Aceita
- **Data:** 2026-12-03
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0003](0003-spring-data-jdbc.md), [ADR-0006](0006-status-da-os-por-politicas.md)

## Contexto

No Event Storming de peças e insumos, adicionar uma peça à OS (durante o
diagnóstico) **apenas reserva** o item. Depois, para cada item reservado, o mecânico
o utiliza (o estoque é baixado na quantidade usada) ou não o utiliza (a reserva é
liberada). O orçamento é gerado ao fim do diagnóstico e pode ser reprovado, então
dar baixa no momento da adição deixaria o estoque errado sempre que um orçamento
fosse recusado. O desafio exige consistência transacional entre uso e baixa de
estoque.

## Opções consideradas

1. **Baixa imediata ao adicionar a peça à OS**: simples, mas exige estorno em toda
   reprovação ou troca de peça, e o estoque mostra peças como consumidas antes do
   uso.
2. **Sem reserva, baixa só no uso**: o estoque físico fica correto, mas duas OS
   podem contar com a mesma peça, e o orçamento pode prometer algo que não existe.
3. **Quantidade em mãos + quantidade reservada**: adicionar reserva, usar dá baixa,
   não usar libera. O disponível é calculado.

## Decisão

Cada `InventoryItem` mantém duas quantidades:

- **em mãos** (`onHand`): o que existe fisicamente;
- **reservada** (`reserved`): o que está comprometido com OS em andamento;
- **disponível** = em mãos − reservada (calculada, não gravada).

Operações:

| Comando | Em mãos | Reservada |
|---|---|---|
| Adicionar exemplares ao estoque | + n | — |
| Adicionar peça/insumo à OS | — | + n (só se houver disponível) |
| Utilizar peça/insumo na OS | − usado | − reservado do item |
| Não utilizar peça/insumo na OS | — | − reservado do item |

A utilização e a baixa no estoque acontecem **na mesma transação**. As quantidades
nunca podem ficar negativas, e a reserva é recusada quando não há disponível
suficiente.

Regras complementares (não explícitas no board, confirmadas em 2026-12-03):

- **Momento de usar/não usar:** a reserva é feita no diagnóstico, e o uso ou não
  uso de cada item é decidido durante a execução (`IN_PROGRESS`).
- **Fim da execução:** as peças/insumos ainda reservados não foram usados e têm a
  reserva liberada ([ADR-0028](0028-fim-da-execucao-libera-reservas-nao-utilizadas.md),
  2026-12-20).
- **Orçamento reprovado:** nada é executado, então todas as reservas da OS são
  liberadas, sem alterar a quantidade em mãos.
- **Exclusão de item:** um `InventoryItem` com reservas ou que aparece em alguma OS
  não pode ser excluído.

Regras do cadastro, acrescentadas na issue #21 (2026-12-16), sem mudar a decisão acima:

- o item nasce com as duas quantidades em zero; as unidades entram pela entrada de
  estoque;
- itens com unidade de medida `UNIT` só têm quantidades inteiras;
- a unidade de medida só muda quando o item não tem quantidade em mãos nem reservada;
- o nome é único, sem diferenciar maiúsculas (índice `uq_inventory_item_name`).

As regras ficam na `InventoryItemApplication` e no construtor do `InventoryItem`
([ADR-0019](0019-entidades-sem-operacoes.md)).

Regras do uso e do não uso, acrescentadas nas issues #41 e #42 (2026-12-27), sem mudar a
decisão acima:

- **Sem tabela de movimentações:** o estoque guarda só as quantidades em mãos e
  reservada. O que cada OS reservou, usou e liberou continua registrado nas linhas dela;
  as entradas de estoque não deixam histórico;
- cada peça/insumo da OS é resolvida uma única vez, em `IN_PROGRESS`: utilizada
  (`USED`) ou não utilizada (`RELEASED`);
- a quantidade usada é informada pelo mecânico, maior que zero e no máximo a reservada
  para a OS. Se for menor, a reserva inteira da linha é encerrada e a sobra volta ao
  disponível;
- o orçamento aprovado não muda, mesmo com uso menor que o reservado, e o status da OS
  também não;
- qualquer funcionário pode registrar o uso ou o não uso na fase 1.

Os comandos são `ExecutionApplication.useInventoryItem` e
`releaseInventoryItemReservation`, que gravam a OS e o estoque na mesma transação
([ADR-0024](0024-transacao-entre-agregados-pela-application.md)).

Falta de estoque, acrescentada na issue #43 (2026-12-27), sem mudar a decisão acima:

- quando a quantidade pedida é maior que a disponível, a reserva é recusada por inteiro
  com `InsufficientStockException` (422, [ADR-0011](0011-padrao-de-erros-da-api.md)), que
  diz o item, a quantidade solicitada e a disponível. Não há reserva parcial: a OS, o
  status dela e o estoque não mudam;
- **sem estoque mínimo na fase 1:** não há quantidade mínima por item nem alerta de
  estoque baixo, que não aparecem no Event Storming nem no enunciado. O disponível de
  cada item pode ser consultado na listagem e no detalhe de peças/insumos;
- **o que foi reservado e não usado** já tem destino nas regras acima: a sobra de um uso
  menor volta ao disponível na hora, e os itens ainda reservados são liberados no fim da
  execução.

Concorrência, decidida na issue #45 (2026-12-27), sem mudar a decisão acima:

- **lock otimista, sem nova tentativa automática:** toda gravação de um `InventoryItem`
  só vale se a `version` ainda for a que foi lida. Se duas OS reservam ou baixam a mesma
  peça ao mesmo tempo, a primeira grava, e a segunda recebe 409
  ([ADR-0011](0011-padrao-de-erros-da-api.md)) sem que nada dela seja gravado. Ao repetir a
  operação, ela parte do estoque atual, e as regras (como a do disponível) são conferidas
  de novo. O `CHECK` `reserved_quantity <= on_hand_quantity` é a última proteção;
- **trade-off aceito:** a segunda operação recebe 409 mesmo quando havia peça para as
  duas. Numa oficina a disputa pelo mesmo item no mesmo instante é rara, e repetir basta;
- alternativas descartadas:
  - **nova tentativa automática:** esconderia quase todos os 409, mas obrigaria a refazer o
    comando inteiro (leitura, regras e gravação), e um pedido enviado duas vezes por engano
    (clique duplo) reservaria a quantidade em dobro em vez de parar no 409;
  - **`UPDATE` condicional** (`... WHERE on_hand_quantity - reserved_quantity >= :qty`): não
    gera conflito desnecessário, mas leva a regra do disponível para o SQL, fora da
    Application e do construtor do `InventoryItem` ([ADR-0016](0016-applications-e-services-no-core.md),
    [ADR-0019](0019-entidades-sem-operacoes.md));
  - **lock pessimista** (`SELECT ... FOR UPDATE`): exige ler e conferir as regras dentro da
    transação, ao contrário da [ADR-0024](0024-transacao-entre-agregados-pela-application.md), e
    faz as operações esperarem umas pelas outras.

`ServiceOrderTransactionsIntegrationTest` roda os casos com requisições simultâneas: duas OS
reservando a última peça, duas OS usando a mesma peça e duas entradas de estoque da mesma
peça.

## Consequências

- **Positivas:** o estoque físico só muda quando a peça é de fato usada; o
  disponível reflete o que já está prometido para outras OS; uma reprovação só
  libera reservas, sem estorno.
- **Negativas / trade-offs:** duas quantidades a manter coerentes; reservas
  esquecidas prendem estoque se a OS não for encerrada.
- **Ações decorrentes:** controle de concorrência no `InventoryItem` (lock
  otimista com `@Version`) para duas OS reservando a mesma peça ao mesmo tempo;
  restrições `CHECK` no banco (`on_hand >= 0`, `reserved >= 0`,
  `reserved <= on_hand`); testes da reserva, uso, liberação e falta de estoque.

## Referências

- [Event Storming](../ddd/Event%20Storming%20-%20Pós-Tech.pdf), fluxo de peças e insumos.
- [CLAUDE.md](../../CLAUDE.md), fluxo 3 "Parts and supplies management".
