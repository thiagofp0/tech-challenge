# ADR-0030: Histórico de status como entidade interna conferida com os marcos

- **Status:** Aceita
- **Data:** 2026-12-22
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0006](0006-status-da-os-por-politicas.md), [ADR-0019](0019-entidades-sem-operacoes.md), [ADR-0022](0022-diagnostico-iniciado-pelo-primeiro-item.md), [ADR-0027](0027-decisao-do-orcamento-e-reprovacao-finaliza-a-os.md), [ADR-0008](0008-jwt-nas-apis-administrativas.md), issue #35, requisito "tempo médio de execução" do Tech Challenge

## Contexto

A issue #35 pede que cada mudança de status da OS fique gravada (de, para, data e
hora), para auditoria e para o cálculo do tempo médio de execução. A tabela
`service_order_status_history` existe desde a migration `V10`, com a coluna
`changed_by` (FK para `app_user`, nula quando quem age é o cliente), mas nada a
preenchia.

Alguns fatos moldam a solução:

- a OS já guarda a data de cada marco em colunas próprias (`opened_at`,
  `diagnosis_started_at`, ...), e cada marco corresponde a exatamente um status. Com
  duas fontes para a mesma data, elas podem divergir;
- pela [ADR-0019](0019-entidades-sem-operacoes.md) as entidades são imutáveis e
  validam o estado inteiro no construtor; a Application monta a instância nova;
- os comandos de abrir a OS, finalizar o diagnóstico, iniciar e finalizar a execução
  e entregar o veículo não sabiam qual funcionário os executava: só as inclusões de
  item recebiam o `sub` do JWT ([ADR-0022](0022-diagnostico-iniciado-pelo-primeiro-item.md));
- o fluxo não tem ciclos: cada status é alcançado no máximo uma vez por OS
  (`UNIQUE (service_order_id, to_status)`).

## Opções consideradas

1. **Gravar o histórico só na infraestrutura** (o repositório compara o status salvo
   com o novo e insere a linha): não muda o domínio, mas o "quem executou" não chega
   ao repositório, e a regra de quando há transição fica fora do `core`.
2. **Evento de domínio por transição, gravado por um ouvinte**: é o desenho do board,
   mas os eventos explícitos ainda não existem (issue #39) e trariam essa
   infraestrutura inteira para esta issue.
3. **Entidade interna do agregado `ServiceOrder`, conferida com os marcos**: a
   Application acrescenta a transição ao criar a OS nova, o construtor confere o
   histórico com o status e os marcos, e o repositório grava as linhas novas. Contra:
   o construtor fica maior e as OS antigas, sem histórico, deixam de carregar.

## Decisão

Adotaremos a opção 3. O histórico é a lista de `ServiceOrderStatusChange` da OS
(`id`, `fromStatus`, `toStatus`, `changedAt`, `changedBy`):

- **Na Application:** cada comando que muda o status acrescenta uma transição, do
  status atual para o status resultante da ação, com a data do marco e o
  `employeeId` do comando. Abrir a OS, finalizar o diagnóstico, iniciar e finalizar a
  execução e entregar o veículo passam a receber o `employeeId` (o `sub` do JWT, como
  as inclusões). Se o status não muda (inclusão numa OS em diagnóstico, aprovação do
  orçamento), não há transição. A reprovação do orçamento gera a transição para
  Finalizada sem funcionário.
- **No agregado:** o construtor exige uma transição por status alcançado (os que têm
  data de marco), cada uma partindo do status anterior, com a data igual à do marco e
  com funcionário em todas, menos na finalização pela reprovação, que não pode ter.
  O histórico fica na ordem do fluxo, qualquer que seja a ordem recebida.
- **Na persistência:** o repositório carrega as linhas com o agregado e insere cada
  transição com `ON CONFLICT (service_order_id, to_status) DO NOTHING`. As linhas
  nunca são apagadas nem alteradas.
- **Na API:** a resposta da OS traz `statusHistory` (de, para, quando, por quem).
- **Sem backfill:** as OS gravadas antes desta decisão não têm histórico; os bancos
  locais com OS antigas são recriados.

## Consequências

- **Positivas:**
  - o histórico não diverge dos marcos: o construtor recusa qualquer diferença;
  - a auditoria registra quem executou cada transição, e a regra está no `core`, com
    testes unitários;
  - o tempo de cada etapa pode ser calculado a partir do histórico ou das colunas de
    marco, que dão o mesmo resultado.
- **Negativas / trade-offs:**
  - a data fica guardada em dois lugares (marco e histórico), o que só se justifica
    porque o construtor confere uma com a outra;
  - OS gravadas antes da issue #35 deixam de carregar, aceitável na fase de
    desenvolvimento;
  - `changed_by` é FK para `app_user`: o `sub` do token precisa ser de um funcionário
    cadastrado, o que os tokens emitidos pela aplicação já garantem.
- **Ações decorrentes:**
  - quando os eventos de domínio existirem (issue #39), cada transição corresponde ao
    evento "Status da OS alterado para X" do board;
  - o cálculo do tempo médio de execução pode usar as colunas de marco, sem juntar com
    o histórico.

## Referências

- [docs/modelo-de-dados.md](../modelo-de-dados.md), tabela 9
  (`service_order_status_history`)
- [docs/ddd/linguagem-ubiqua.md](../ddd/linguagem-ubiqua.md): "Transição de Status",
  "Histórico de Status da OS"
- [Event Storming, fluxo da OS](https://www.figma.com/board/aNnqaoEU9iidkZAuFfqXqk/Event-Storming---P%C3%B3s-Tech?node-id=53-2307):
  eventos "Status da OS alterado para ..."
