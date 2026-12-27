# ADR-0031: Eventos de domínio da OS publicados pela Application após a gravação

- **Status:** Aceita
- **Data:** 2026-12-23
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0006](0006-status-da-os-por-politicas.md), [ADR-0019](0019-entidades-sem-operacoes.md), [ADR-0024](0024-transacao-entre-agregados-pela-application.md), [ADR-0026](0026-envio-do-orcamento-por-email.md), [ADR-0030](0030-historico-de-status-conferido-com-os-marcos.md), issue #39

## Contexto

O Event Storming descreve a OS como uma sequência de eventos ("EV", no passado) aos quais
as políticas ("POL") reagem. Até a issue #39, os eventos não existiam no código: os
comandos mudavam o status na própria transação (ADR-0006) e chamavam o
`CustomerNotificationService` diretamente para os dois e-mails do cliente (ADR-0026). A
regra de quando cada e-mail sai ficava espalhada por `finishDiagnosis`, `decideQuote` e
`finishExecution`.

Restrições:

- o `core` não depende do Spring (ADR-0002, verificado pelo `ArchitectureTest`);
- as entidades são imutáveis e sem operações (ADR-0019), então o agregado não pode
  acumular uma lista de eventos pendentes;
- a mudança de status, o orçamento e as reservas precisam continuar na mesma transação
  do comando, cuja atomicidade está provada pela issue #38;
- a resposta da API diz se o e-mail saiu (`quoteEmailSent`, `customerNotified`).

## Opções consideradas

1. **Port no core e `ApplicationEventPublisher` na infraestrutura**: a Application cria
   os eventos e os publica depois da gravação. Respeita ADR-0002 e ADR-0019; a
   publicação fica explícita em cada comando.
2. **Eventos acumulados no agregado e publicados pelo repositório**: o padrão comum do
   DDD, mas exige estado mutável na entidade (contra ADR-0019) e põe a publicação dentro
   da transação.
3. **Eventos devolvidos no resultado e despachados pelo controller**: sem port novo, mas
   cada adaptador de entrada precisaria lembrar de despachar.
4. **Todas as mudanças de status como reações a eventos**: mais próximo do desenho do
   board, mas espalha a máquina de estados (`ServiceOrderAction`) por handlers e arrisca
   a atomicidade já provada.

## Decisão

Adotaremos a opção 1, com **só os efeitos externos** reagindo aos eventos.

- Os eventos são `record`s em `core/domain/events`, com o nome do board no passado:
  `ServiceOrderOpened`, `RequestedRepairJobAdded`, `UnrequestedRepairJobAdded`,
  `InventoryItemReserved`, `InventoryItemReservationReleased`, `DiagnosisFinished`,
  `QuoteGenerated`, `QuoteApproved`, `QuoteRejected`, `ExecutionStarted`,
  `ExecutionFinished`, `VehicleDelivered` e `ServiceOrderStatusChanged` ("Status da OS
  alterado para X"). Todos implementam `DomainEvent` (`core/domain/base/events`): o id
  do agregado e o momento do fato. Levam só ids, status, quantidades e valores, nenhum
  dado pessoal.
- A `ServiceOrderApplication` monta os eventos de cada comando e os publica pelo port
  `DomainEventService` **depois da gravação** (depois do commit, quando há transação).
  Um comando que falha não publica nada. Os `ServiceOrderStatusChanged` saem das
  transições novas do histórico de status (ADR-0030), então os dois nunca divergem.
- A publicação é **síncrona e em memória**, sem tabela de eventos. O
  `DomainEventServiceImpl` (`infrastructure/plugin/events`) entrega cada evento, na
  ordem, num envelope `PublishedDomainEvent<E>` pelo `ApplicationEventPublisher`. O
  envelope informa o tipo do evento ao Spring, para que cada listener receba só o seu.
- As políticas de notificação ficam no core, em `CustomerNotificationPolicy`:
  `QuoteGenerated` envia o orçamento; `ServiceOrderStatusChanged` para `FINISHED` avisa
  que a OS foi finalizada (pelos dois caminhos: execução e reprovação). O
  `CustomerNotificationPolicyListener` liga os eventos a ela.
- O `publish` devolve se todas as políticas que reagiram foram cumpridas. É daí que vêm
  `quoteEmailSent` e `customerNotified`. Uma falha (provedor fora do ar, cliente ou
  veículo não encontrado, listener que lança exceção) fica no log e no resultado, e não
  desfaz o comando.
- O `DomainEventLogListener` registra cada evento no log.

## Consequências

- **Positivas:** os fatos do board aparecem no código com os mesmos nomes; a regra de
  quando cada e-mail sai fica num só lugar; um efeito novo (métricas, outro canal de
  notificação) é um listener novo, sem mexer nos comandos; a atomicidade da #38 não
  muda.
- **Negativas / trade-offs:** sem persistência, um evento se perde se o processo cair
  entre o commit e a reação (o e-mail não sai, como já acontecia antes); a publicação
  síncrona deixa a resposta esperar o envio do e-mail; o cliente e o veículo do e-mail
  são lidos depois do commit, então o comando não falha mais com 404 quando eles somem
  (o e-mail só não sai).
- **Ações decorrentes:** um evento novo do board vira um `record` em
  `core/domain/events` publicado pelo comando que o causa; se a entrega precisar ser garantida, revisar esta ADR para usar uma tabela
  de eventos (outbox).

## Atualizações

- **Uso da peça/insumo (issues #41 e #42, 2026-12-27):** dois eventos novos,
  `InventoryItemUsed` ("Utilizou peça/insumo em OS") e `InventoryItemStockDeducted`
  ("Diminuiu x unidades da peça/insumo no estoque"). O segundo é um fato do
  `InventoryItem`, que é o agregado do evento, e leva também o id da OS que o causou. Se
  sobra parte da reserva, o uso publica também `InventoryItemReservationReleased` com a
  sobra; o não uso publica só este.

## Referências

- [Event Storming](../ddd/Event%20Storming%20-%20Pós-Tech.pdf), timelines "Comandos, atores e políticas".
- [CLAUDE.md](../../CLAUDE.md), seções "Domain-Driven Design" e "Domain flows".
