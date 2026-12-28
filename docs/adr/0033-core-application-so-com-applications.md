# ADR-0033: core/application só com Applications

- **Status:** Aceita
- **Data:** 2026-12-27
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0016](0016-applications-e-services-no-core.md), [ADR-0017](0017-command-objects.md), [ADR-0029](0029-regras-de-arquitetura-com-archunit.md), [ADR-0031](0031-eventos-de-dominio-da-os.md), [ADR-0032](0032-applications-da-os-por-fase.md)

## Contexto

A pasta `core/application` acumulou classes que não são casos de uso: resultados de
comandos, modelos de leitura, regras comuns às Applications da OS e a
`CustomerNotificationPolicy`. O nome não dizia o papel de cada uma, e os ports
(`ServiceOrderService`, `ServiceOrderRepository`) dependiam da pasta dos casos de uso
por causa do resumo da listagem.

## Opções consideradas

1. **Subpastas em `core/application`**: mudança menor, mas a pasta continua misturada e
   os ports continuam dependendo dela.
2. **Um lugar e um sufixo para cada papel**: mais pastas em `core/domain`, mas o nome e
   a pasta dizem o que a classe é.

Para a notificação do cliente, também foi considerado manter `CustomerNotificationPolicy`
numa pasta `core/policies`: conserva o termo do Event Storming e não abre exceção à
ADR-0017, mas cria mais um tipo de classe para um caso só. Preferimos menos tipos.

## Decisão

Adotaremos **um lugar e um sufixo para cada papel**:

| Pasta | Sufixo | Papel |
|---|---|---|
| `core/application` | `Application` | casos de uso, e só eles |
| `core/domain/results` | `Result` | o que uma Application devolve quando não é uma entidade (records), incluindo modelos de leitura; o par dos Command Objects |
| `core/domain/rules` | `Rules` | regras usadas por mais de uma Application: funções puras, sem Services |

- `QuoteReview` e `ServiceOrderSummary` passam a `QuoteReviewResult` e
  `ServiceOrderSummaryResult`.
- `ServiceOrderTransitionRules` e `InventoryReservationRules` só calculam. Buscar e
  gravar, inclusive a transação da OS com o estoque, fica na Application.
- `CustomerNotificationPolicy` passa a `CustomerNotificationApplication`, com os casos de
  uso `sendQuoteForApproval` e `notifyServiceOrderFinished`. A entrada deles é o evento de
  domínio que dispara a política, e não um Command Object, porque não há requisição. O
  listener passa a `CustomerNotificationListener`.
- OS, cliente ou veículo não encontrado na notificação lança `NotFoundException`, como nas
  outras Applications. O `DomainEventServiceImpl` registra a falha e marca a política como
  não cumprida, como já fazia com qualquer exceção de um listener.

O `ArchitectureTest` verifica os sufixos e o sentido das dependências.

## Consequências

- **Positivas:** o papel da classe aparece no nome e na pasta; os ports não dependem mais
  dos casos de uso; o teste impede que a mistura volte.
- **Negativas / trade-offs:** `QuoteApplication` e `ExecutionApplication` repetem os
  métodos curtos que buscam o estoque e o gravam com a OS.
- **Ações decorrentes:** uma regra só vai para `rules` quando mais de uma Application a
  usa; as outras continuam na Application ou no construtor. Onde a ADR-0031 cita
  `CustomerNotificationPolicy`, valem os nomes desta ADR.

## Referências

- [Linguagem ubíqua](../ddd/linguagem-ubiqua.md).
