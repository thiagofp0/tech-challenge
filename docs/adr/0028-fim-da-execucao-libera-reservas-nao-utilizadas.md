# ADR-0028: Fim da execução libera as reservas não utilizadas

- **Status:** Aceita
- **Data:** 2026-12-20
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0006](0006-status-da-os-por-politicas.md), [ADR-0009](0009-reserva-e-baixa-de-estoque.md), [ADR-0024](0024-transacao-entre-agregados-pela-application.md), [ADR-0026](0026-envio-do-orcamento-por-email.md), [ADR-0027](0027-decisao-do-orcamento-e-reprovacao-finaliza-a-os.md), issue #32 (máquina de estados), issue #42 (uso da peça), Event Storming, fluxos 1.7 e 3.1

## Contexto

Pela ADR-0009, as peças/insumos são reservados no diagnóstico e, durante a execução
(`IN_PROGRESS`), o mecânico decide para cada um se o utiliza (baixa no estoque) ou não
(libera a reserva). O board não diz o que acontece com um item que ainda está reservado
quando o mecânico dá o comando "Finaliza o serviço no veículo".

A issue #32 cria esse comando antes da issue #42, que cria o uso e o não uso de cada
item. Até lá, toda OS chegaria ao fim da execução com as peças ainda reservadas. Uma
reserva que fica presa numa OS finalizada tira o item do disponível para sempre: é a
"reserva esquecida" que a ADR-0009 aponta como risco.

## Opções consideradas

1. **Recusar o fim da execução com itens reservados**: fiel à ADR-0009, mas nenhuma OS
   com peças poderia ser finalizada até a issue #42, e depois dela o mecânico teria de
   resolver item por item antes de finalizar.
2. **Usar automaticamente o que está reservado**: dá baixa na quantidade reservada.
   Presume que tudo foi usado, o que o mecânico não confirmou, e mexe na quantidade em
   mãos sem um comando de uso.
3. **Liberar automaticamente o que está reservado**: o que o mecânico não marcou como
   usado não foi usado. A reserva volta ao disponível e a quantidade em mãos não muda,
   como na reprovação do orçamento (ADR-0027).

## Decisão

Adotaremos a liberação automática das reservas não utilizadas no fim da execução.

- `ServiceOrderApplication.finishExecution` leva a OS de `IN_PROGRESS` a `FINISHED`.
  Cada linha de peça/insumo ainda `RESERVED` vira `RELEASED`, com a data do fim. A
  quantidade reservada do item no estoque diminui e a em mãos não muda. Linhas já
  `USED` ou `RELEASED` não mudam.
- A OS e as peças/insumos do estoque são gravados na mesma transação (ADR-0024). O lock
  otimista recusa uma gravação concorrente.
- O construtor do `ServiceOrder` passa a garantir que uma OS a partir de `FINISHED` não
  tem nenhuma peça/insumo `RESERVED`. A regra vale para os dois caminhos até a
  finalização: na reprovação, todas as reservas já eram liberadas.
- O fim da execução e a finalização são o mesmo momento (`execution_finished_at` =
  `finished_at`). Depois da gravação, o cliente recebe o aviso de OS finalizada, como na
  reprovação (ADR-0026).

## Consequências

- **Positivas:** nenhuma reserva fica presa numa OS finalizada; o comando de fim da
  execução funciona antes e depois da issue #42; o mesmo tratamento das reservas vale
  para a reprovação e para o fim da execução.
- **Negativas / trade-offs:** se o mecânico esquecer de registrar o uso de uma peça, ela
  é liberada e o estoque em mãos fica maior que o real até um ajuste. Uma peça usada
  precisa ser marcada como usada antes do fim da execução.
- **Ações decorrentes:** a issue #42 criou o uso e o não uso de cada item em
  `IN_PROGRESS` (`useInventoryItem` e `releaseInventoryItemReservation`), que mudam a linha para `USED` ou `RELEASED` antes do fim da execução;
  a documentação da API e da linguagem ubíqua avisa que o fim da execução libera o que
  continua reservado.

## Referências

- [Event Storming](../ddd/Event%20Storming%20-%20Pós-Tech.pdf), fluxos 1.7 e 3.1.
- [Linguagem ubíqua](../ddd/linguagem-ubiqua.md): Execução do Serviço, Finalização do Serviço, Abdicação de Reserva.
