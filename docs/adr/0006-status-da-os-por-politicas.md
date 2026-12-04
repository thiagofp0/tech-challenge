# ADR-0006: Status da OS muda apenas por políticas de domínio

- **Status:** Aceita
- **Data:** 2026-12-03
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md), [ADR-0009](0009-reserva-e-baixa-de-estoque.md), [ADR-0010](0010-decisao-do-orcamento-por-email.md)

## Contexto

No Event Storming, toda mudança de status da ordem de serviço segue o mesmo padrão:
um ator emite um comando de negócio, o agregado emite um evento, e uma política
reage ao evento mudando o status (`EV → POL → CMD "altera status" → EV "status
alterado"`). Nenhum ator muda o status diretamente. As transições válidas são:

```text
RECEIVED → IN_DIAGNOSIS → AWAITING_APPROVAL ─┬─ aprovado → IN_PROGRESS → FINISHED → DELIVERED
                                             └─ reprovado ───────────────→ FINISHED → DELIVERED
```

O desafio também exige tratamento de transações nos fluxos principais, como a
mudança de status junto com a geração do orçamento.

## Opções consideradas

1. **Endpoint genérico para alterar o status** (`PATCH /service-orders/{id}/status`):
   simples, mas permite pular etapas, deixa as regras espalhadas e não registra o
   fato de negócio que causou a mudança.
2. **Status como consequência de comandos de negócio**: cada comando (iniciar
   diagnóstico, finalizar diagnóstico, iniciar serviço etc.) é um caso de uso, e o
   agregado aplica a transição e valida o estado de origem.

## Decisão

O status da OS **nunca é definido diretamente** pela API. Cada comando do Event
Storming vira um caso de uso e um endpoint de ação (por exemplo,
`POST /service-orders/{id}/diagnosis/start`), e o agregado `ServiceOrder`:

- valida se o comando é permitido no status atual e rejeita transições inválidas;
- aplica a nova situação e registra os instantes relevantes (início e fim da
  execução, usados no tempo médio de execução);
- quando um comando tem efeitos combinados, eles acontecem na mesma transação. Em
  especial, finalizar o diagnóstico muda o status para `AWAITING_APPROVAL` **e**
  gera o `Quote` num único passo.

Efeitos externos (envio de e-mails) reagem à mudança já gravada e não fazem parte
da transação do agregado.

## Consequências

- **Positivas:** impossível deixar a OS num status inválido pela API; as regras
  ficam concentradas no agregado e são testáveis em unidade; a API expressa a
  linguagem do negócio.
- **Negativas / trade-offs:** mais endpoints e casos de uso do que um CRUD de
  status; corrigir um status errado exige um fluxo próprio, se for necessário.
- **Ações decorrentes:** implementar a máquina de estados no `ServiceOrder` com
  testes cobrindo transições válidas e inválidas; decidir como os e-mails são
  disparados após a gravação (chamada após o commit ou eventos de domínio).

## Referências

- [Event Storming](../ddd/Event%20Storming%20-%20Pós-Tech.pdf), fluxo de criação e execução da OS.
- [CLAUDE.md](../../CLAUDE.md), seção "Domain flows".
