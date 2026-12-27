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

Controle de estoque completo, acrescentado nas issues #41 e #42 (2026-12-27), sem mudar a
decisão acima:

- **Sem tabela de movimentações:** as entradas, reservas, usos e liberações mudam só as
  duas quantidades do item; não há histórico de movimentações do estoque. O que aconteceu
  com cada peça numa OS fica na linha dela (quantidade reservada, usada, situação e
  data). As entradas de estoque não deixam registro próprio.
- **Decisão de uso:** só em `IN_PROGRESS` e uma única vez por item da OS, com
  `POST /service-orders/{id}/inventory-items/{inventoryItemId}/use` (com a quantidade
  usada) ou `.../release`. O status e o orçamento da OS não mudam.
- **Uso parcial:** a quantidade usada é maior que zero e no máximo a reservada. A reserva
  é consumida inteira, então a sobra volta ao disponível no mesmo passo.

## Consequências

- **Positivas:** o estoque físico só muda quando a peça é de fato usada; o
  disponível reflete o que já está prometido para outras OS; uma reprovação só
  libera reservas, sem estorno.
- **Negativas / trade-offs:** duas quantidades a manter coerentes; reservas
  esquecidas prendem estoque se a OS não for encerrada; sem histórico de movimentações,
  não dá para auditar quando e por quem cada entrada foi feita.
- **Ações decorrentes:** controle de concorrência no `InventoryItem` (lock
  otimista com `@Version`) para duas OS reservando a mesma peça ao mesmo tempo;
  restrições `CHECK` no banco (`on_hand >= 0`, `reserved >= 0`,
  `reserved <= on_hand`); testes da reserva, uso, liberação e falta de estoque.

## Referências

- [Event Storming](../ddd/Event%20Storming%20-%20Pós-Tech.pdf), fluxo de peças e insumos.
- [CLAUDE.md](../../CLAUDE.md), fluxo 3 "Parts and supplies management".
