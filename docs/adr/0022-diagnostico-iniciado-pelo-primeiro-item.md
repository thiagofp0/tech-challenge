# ADR-0022: Diagnóstico iniciado pela inclusão do primeiro item da OS

- **Status:** Aceita
- **Data:** 2026-12-19
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0006](0006-status-da-os-por-politicas.md) (status só por políticas), [ADR-0008](0008-jwt-nas-apis-administrativas.md) (o token identifica o funcionário), [ADR-0019](0019-entidades-sem-operacoes.md), issue #27 (inclusão de serviços na OS), issue #28 (inclusão de peças), issue #32 (máquina de estados), Event Storming, fluxo 1.4

## Contexto

No Event Storming, o diagnóstico tem um comando próprio. O mecânico escolhe a OS na
"Tela de listagem de OS Recebidas" e dá o comando "Inicia o diagnóstico no sistema".
Ele leva à política "Quando iniciar o diagnóstico, mudar o status para Em diagnóstico".
Só então, com a OS "Em Diagnóstico", o mecânico adiciona os serviços solicitados, os não
solicitados e as peças.

O agregado `ServiceOrder` exige um mecânico responsável e a data de início do
diagnóstico a partir de `IN_DIAGNOSIS`. O board deixa em aberto como o mecânico é
designado.

Ao implementar a inclusão de serviços (issue #27), decidiu-se que o mecânico não precisa
de um passo separado: começar a registrar o que o carro precisa já é começar o
diagnóstico.

## Opções consideradas

1. **Comando explícito "Inicia o diagnóstico"**, como no board: segue o board à risca,
   mas obriga o mecânico a dar um comando a mais, que não registra nada além do início.
   Uma OS poderia ficar "Em Diagnóstico" sem nenhum item.
2. **Início automático na inclusão do primeiro item**: o mecânico vai direto à
   inclusão. A mudança de status continua sendo uma política que reage a um evento
   (ADR-0006), só que o evento é outro.
3. **As duas formas**: mais caminhos para o mesmo estado, e duas regras de designação
   do mecânico para manter.

## Decisão

Adotaremos o início automático (opção 2), que substitui o comando "Inicia o
diagnóstico no sistema" do board. A política passa a ser:

> **Quando o primeiro item (serviço ou peça/insumo) é adicionado a uma OS Recebida, o
> diagnóstico é iniciado e o status muda para Em diagnóstico.**

- A inclusão de itens (serviço solicitado, serviço não solicitado e, na issue #28,
  peça/insumo) é aceita com a OS `RECEIVED` ou `IN_DIAGNOSIS`. A partir de
  `AWAITING_APPROVAL` ela é recusada (422), porque o orçamento já foi gerado com os
  itens da OS.
- Numa OS `RECEIVED`, o funcionário que adiciona o primeiro item (o `sub` do JWT, ADR-0008)
  passa a ser o **mecânico responsável**, e o momento da inclusão é o **início do
  diagnóstico**. Na fase 1 não se confere o papel do funcionário: qualquer funcionário
  autenticado pode incluir itens, como nas demais APIs administrativas.
- Numa OS já `IN_DIAGNOSIS`, o mecânico responsável e o início do diagnóstico não mudam,
  mesmo que outro funcionário adicione o item.
- A regra fica na `ServiceOrderApplication`, que cria a nova instância da OS com o
  status, o mecânico e a data (ADR-0019). Nenhuma API define o status diretamente.

## Consequências

- **Positivas:** um passo a menos para o mecânico. A OS só chega ao diagnóstico com pelo
  menos um item. A designação do mecânico, que o board deixava em aberto, passa a ter uma
  regra.
- **Negativas / trade-offs:** afasta-se do board, que mostra o comando explícito. O
  mecânico responsável é quem adicionou o primeiro item, sem conferência de papel, e
  reatribuir a OS a outro mecânico não está previsto.
- **Ações decorrentes:** a issue #32 (máquina de estados) não cria o endpoint de início
  do diagnóstico. A inclusão de peças (issue #28) reaproveita a mesma política. A
  `linguagem-ubiqua.md`, o fluxo 1.4 do `CLAUDE.md` e o `docs/modelo-de-dados.md`
  descrevem a política nova.

## Referências

- [docs/ddd/linguagem-ubiqua.md](../ddd/linguagem-ubiqua.md): políticas "Inclusão do Primeiro Item → Início do Diagnóstico" e "Itens da OS Somente até o Fim do Diagnóstico".
- Event Storming, fluxo da Ordem de Serviço: [FigJam](https://www.figma.com/board/aNnqaoEU9iidkZAuFfqXqk/Event-Storming---P%C3%B3s-Tech?node-id=53-2307).
