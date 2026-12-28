# ADR-0032: Applications da OS divididas por fase

- **Status:** Aceita
- **Data:** 2026-12-27
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0006](0006-status-da-os-por-politicas.md), [ADR-0016](0016-applications-e-services-no-core.md), [ADR-0019](0019-entidades-sem-operacoes.md), [ADR-0024](0024-transacao-entre-agregados-pela-application.md), fluxos 1, 2 e 3.1 do Event Storming

## Contexto

As regras de transição ficam na Application, e não na entidade (ADR-0019), e a
`ServiceOrderApplication` reunia todos os comandos da OS. Com o fluxo completo, ela
passou de 800 linhas e recebia oito dependências, embora cada comando usasse só parte
delas. O teste dela passou de 1.900 linhas.

## Opções consideradas

1. **Manter uma Application por agregado**: tudo num lugar só, mas a classe cresce a
   cada comando novo.
2. **Uma Application por comando**: classes mínimas, mas cerca de quinze, com as
   regras de uma mesma fase espalhadas.
3. **Uma Application por fase da OS**: segue os passos do Event Storming, e os
   comandos que mudam juntos ficam juntos.

## Decisão

Adotaremos **uma Application por fase da OS**, todas em `core/application`:

| Application | Fluxo | Comandos |
|---|---|---|
| `ServiceOrderApplication` | 1.3, 1.9 e 2 | abertura, entrega, listagem, detalhe e consulta de status |
| `DiagnosisApplication` | 1.4 e 1.5 | inclusão de serviços e peças/insumos, fim do diagnóstico |
| `QuoteApplication` | 1.6 e 1.8 | conferência e decisão do orçamento |
| `ExecutionApplication` | 1.7 e 3.1 | início e fim da execução, uso ou não das peças/insumos |

As regras que as fases têm em comum ficam em `core/domain/rules`
([ADR-0033](0033-core-application-so-com-applications.md)):

- `ServiceOrderTransitionRules`: recusa das transições inválidas, montagem do estado novo,
  histórico e eventos de mudança de status;
- `InventoryReservationRules`: como ficam as linhas da OS e o estoque quando uma reserva é
  usada ou liberada.

Uma Application não chama outra. O agregado continua um só: `ServiceOrder`, com um só
repositório e um só `ServiceOrderService`. A API não muda.

## Consequências

- **Positivas:** cada classe cabe numa leitura e só recebe as dependências que usa; os
  testes acompanham a divisão.
- **Negativas / trade-offs:** o ciclo completo da OS não está mais num arquivo só; a
  visão geral fica na tabela `ServiceOrderAction`, conferida por
  `ServiceOrderApplicationTransitionMatrixTest`.
- **Ações decorrentes:** um comando novo da OS entra na Application da fase dele. As
  ADRs anteriores que citam `ServiceOrderApplication` como dona de um comando valem para
  a Application da tabela acima.

## Referências

- [Linguagem ubíqua](../ddd/linguagem-ubiqua.md).
