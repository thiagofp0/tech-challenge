# ADR-0025: Orçamento com o preço congelado na inclusão do item na OS

- **Status:** Aceita
- **Data:** 2026-12-20
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0006](0006-status-da-os-por-politicas.md) (status e orçamento num só passo), [ADR-0015](0015-valores-monetarios.md) (valores monetários), [ADR-0019](0019-entidades-sem-operacoes.md), [ADR-0022](0022-diagnostico-iniciado-pelo-primeiro-item.md), issue #29 (geração automática do orçamento), Event Storming, fluxo 1.5

## Contexto

Ao fim do diagnóstico, a política "Quando o diagnóstico é finalizado o status muda para
Aguardando Aprovação e gera o orçamento" calcula o `Quote` a partir dos serviços e das
peças/insumos da OS. A issue #29 deixou em aberto qual preço entra nessa soma:

- o preço de cada item no momento em que ele foi adicionado à OS;
- o preço atual do catálogo (`RepairJob`) e do estoque (`InventoryItem`) no momento em
  que o orçamento é gerado.

As linhas da OS (`ServiceOrderRepairJob` e `ServiceOrderInventoryItem`) já guardam uma
cópia do nome e do preço do momento da inclusão (issues #27 e #28). A linguagem ubíqua
diz que alterar o preço de tabela vale só para as próximas OS. O construtor do
`ServiceOrder` confere que os totais do orçamento batem com as linhas da OS.

O diagnóstico pode durar horas ou dias, e o preço de tabela pode mudar nesse intervalo.

## Opções consideradas

1. **Preço congelado na inclusão**: o orçamento soma as linhas da OS como estão. É
   coerente com a cópia de preço que as linhas já guardam e com a regra do "Preço de
   Tabela". O valor que o mecânico vê ao incluir o item é o que vai para o cliente. Não
   lê outros agregados na geração. Por outro lado, uma mudança de preço feita durante o
   diagnóstico não chega à OS.
2. **Preço relido na geração**: antes de somar, cada linha é atualizada com o preço
   atual do catálogo e do estoque. O orçamento fica com o preço mais recente, mas a
   geração passa a ler todos os itens de outros agregados. O preço gravado na linha
   deixa de valer, e o valor pode mudar entre a inclusão e o orçamento sem que o
   mecânico perceba.

## Decisão

Adotaremos a opção 1: o orçamento usa o preço congelado em cada linha no momento em que
o item entrou na OS.

- `Quote.generate(...)` soma preço × quantidade dos serviços e preço × quantidade
  reservada das peças/insumos, com os preços das próprias linhas.
- `ServiceOrderApplication.finishDiagnosis` não consulta o `RepairJobService` nem o
  `InventoryItemService`. Só o agregado `ServiceOrder` muda, e a gravação dele leva o
  status, a data do fim do diagnóstico e o orçamento numa transação.
- Para cobrar um preço novo numa OS ainda em diagnóstico, o item precisa ser incluído
  de novo. Hoje não há remoção de item, então essa correção fica fora da fase 1.

## Consequências

- **Positivas:** o valor mostrado ao incluir o item é o valor do orçamento; a geração é
  simples, não depende de outros agregados e não precisa do `TransactionService`; o
  `ServiceOrder` já garante que os totais conferem com as linhas.
- **Negativas / trade-offs:** uma mudança de preço de tabela durante o diagnóstico não
  chega às OS já em andamento.
- **Ações decorrentes:** a linguagem ubíqua registra o termo "Preço Congelado"; a
  documentação do endpoint `POST /service-orders/{id}/diagnosis/finish` diz qual preço
  é usado.

## Referências

- [Linguagem ubíqua](../ddd/linguagem-ubiqua.md): "Preço de Tabela", "Serviço na OS", "Peça/Insumo na OS", "Orçamento".
- [Event Storming](../ddd/Event%20Storming%20-%20Pós-Tech.pdf), fluxo de criação e execução da OS (fim do diagnóstico).
