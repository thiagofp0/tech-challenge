# Modelo de dados

Descrição das tabelas iniciais do banco (PostgreSQL), criadas pelas
migrations Flyway em `src/main/resources/db/migration`. O modelo segue os agregados
do [Event Storming](ddd/infos-ddd.md) e as decisões das ADRs, em especial
[ADR-0003](adr/0003-spring-data-jdbc.md) (Spring Data JDBC),
[ADR-0004](adr/0004-postgresql.md) (PostgreSQL),
[ADR-0006](adr/0006-status-da-os-por-politicas.md) (status por políticas),
[ADR-0008](adr/0008-jwt-nas-apis-administrativas.md) (JWT),
[ADR-0009](adr/0009-reserva-e-baixa-de-estoque.md) (estoque) e
[ADR-0010](adr/0010-decisao-do-orcamento-por-email.md) (decisão do orçamento).

## Convenções

- **Nomes:** tabelas e colunas em inglês, em `snake_case` e no singular
  ([ADR-0005](adr/0005-idioma-do-codigo.md)). `user` é palavra reservada no
  PostgreSQL, por isso a tabela de usuários se chama `app_user`.
- **Chave primária:** `UUID` gerado pela aplicação, no domínio. Ids sequenciais
  seriam fáceis de adivinhar ([ADR-0007](adr/0007-consulta-de-status-pelo-cliente.md)).
- **Coluna `version`:** existe nas raízes de agregado. Serve ao lock otimista
  (`@Version`) e indica ao Spring Data JDBC se o registro é novo: como o id já vem
  preenchido pela aplicação, sem ela todo `save()` viraria `UPDATE`.
- **Enums:** `VARCHAR` com `CHECK (col IN (...))`, em vez do tipo `ENUM` do
  PostgreSQL. Mapeia direto para o enum Java e é mais fácil de alterar numa
  migration.
- **Valores em dinheiro:** `NUMERIC(10,3)`, a mesma escala do value object `Money`
  (3 casas, arredondamento `HALF_EVEN`; [ADR-0015](adr/0015-valores-monetarios.md)).
  O domínio já admite outras moedas, mas a moeda ainda não é persistida: por
  enquanto todos os valores gravados estão em reais. Alterado de `NUMERIC(12,2)`
  pela migration `V11__change_money_columns_scale.sql`.
- **Datas e horas:** `TIMESTAMPTZ`. As colunas de auditoria `created_at` e
  `updated_at` têm `DEFAULT now()` em todas as tabelas que as têm (as raízes de
  agregado e `app_user`; `service_order` tem só `updated_at`, porque a criação é
  `opened_at`). As datas de eventos do
  negócio (`opened_at`, `added_at`, `generated_at`, `changed_at` etc.) não têm
  valor padrão: o domínio as preenche.
- **Chaves estrangeiras:** `ON DELETE RESTRICT` entre agregados diferentes e
  `ON DELETE CASCADE` dentro do agregado `ServiceOrder`.
- **Cópias de nome e preço:** quando um serviço ou peça entra na OS, o nome e o
  preço daquele momento são copiados para a OS. Assim o orçamento não muda se o
  catálogo ou o estoque forem alterados depois.

## Relacionamentos

```text
customer 1──N vehicle
customer 1──N service_order N──1 vehicle
service_order 1──N service_order_service N──1 repair_job
service_order 1──N service_order_inventory_item N──1 inventory_item
service_order 1──0..1 quote
service_order 1──N service_order_status_history
app_user (mecânico) 1──N service_order
```

| Tabela | Agregado (código) | Papel |
|---|---|---|
| `customer` | `Customer` | raiz |
| `vehicle` | `Vehicle` | raiz |
| `repair_job` | `RepairJob` | raiz |
| `inventory_item` | `InventoryItem` | raiz |
| `service_order` | `ServiceOrder` | raiz |
| `service_order_service` | `ServiceOrder` | entidade interna (`ServiceOrderRepairJob`) |
| `service_order_inventory_item` | `ServiceOrder` | entidade interna (`ServiceOrderInventoryItem`) |
| `quote` | `ServiceOrder` | entidade interna (`Quote`) |
| `service_order_status_history` | `ServiceOrder` | entidade interna (`ServiceOrderStatusChange`, histórico de status) |
| `app_user` | `Employee` (funcionário, fora dos agregados do Event Storming) | funcionários: autenticação e mecânico responsável pela OS |

## Tabelas

### 1. `customer`: cliente

| Coluna | Tipo | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | **PK** | Identificador interno do cliente. |
| `name` | `VARCHAR(150)` | `NOT NULL` | Nome completo (pessoa física) ou razão social (pessoa jurídica). |
| `document_type` | `VARCHAR(4)` | `NOT NULL`, `CHECK IN ('CPF','CNPJ')` | Tipo do documento: CPF para pessoa física, CNPJ para pessoa jurídica. |
| `document_number` | `VARCHAR(14)` | `NOT NULL` | Número do documento sem pontos, barra ou traço. Tem 11 caracteres se for CPF e 14 se for CNPJ. É texto porque o CNPJ pode ser alfanumérico. |
| `email` | `VARCHAR(254)` | `NOT NULL` | E-mail que recebe o orçamento e o aviso de serviço finalizado, com o domínio em minúsculas. |
| `phone` | `VARCHAR(20)` | `NOT NULL` | Telefone de contato, só com os dígitos (DDD e número, com ou sem o código do país 55). Não é usado nas notificações. Era opcional até a migration `V14` (issue #18). |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Data e hora do cadastro. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Data e hora da última alteração. |
| `version` | `BIGINT` | `NOT NULL` | Versão para lock otimista e para identificar registro novo. |

Restrições da tabela:

- `UNIQUE (document_type, document_number)`;
- `CHECK ((document_type = 'CPF' AND length(document_number) = 11) OR (document_type = 'CNPJ' AND length(document_number) = 14))`.

A `CustomerApplication` confere a unicidade do documento antes de gravar (no cadastro
e na alteração, issue #18), e a restrição `UNIQUE` a garante quando duas requisições
gravam o mesmo documento ao mesmo tempo. Um cliente que aparece em alguma OS ou tem
veículos não pode ser excluído: a aplicação recusa a exclusão com uma mensagem, e as
FKs `RESTRICT` de `vehicle` e `service_order` cobrem a concorrência.

### 2. `vehicle`: veículo

| Coluna | Tipo | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | **PK** | Identificador interno do veículo. |
| `customer_id` | `UUID` | `NOT NULL`, **FK** → `customer(id)` `RESTRICT` | Cliente dono atual do veículo. Muda na transferência para outro cliente. |
| `license_plate` | `VARCHAR(7)` | `NOT NULL`, **`UNIQUE`**, `CHECK (license_plate ~ '^[A-Z]{3}[0-9][A-Z0-9][0-9]{2}$')` | Placa em maiúsculas e sem hífen, no padrão antigo (`ABC1234`) ou Mercosul (`ABC1D23`). |
| `brand` | `VARCHAR(50)` | `NOT NULL` | Marca do veículo (ex.: Fiat). |
| `model` | `VARCHAR(80)` | `NOT NULL` | Modelo do veículo (ex.: Argo). |
| `model_year` | `SMALLINT` | `NOT NULL`, `CHECK (model_year >= 1900)` | Ano do modelo. O domínio (`ModelYear`) aceita até o ano seguinte ao atual. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Data e hora do cadastro. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Data e hora da última alteração. |
| `version` | `BIGINT` | `NOT NULL` | Versão para lock otimista e para identificar registro novo. |

Índice em `customer_id`, usado na tela "veículos do cliente".

A placa é única no sistema todo, não só entre os veículos do cliente (issue #19): uma
placa identifica um único bem. A `VehicleApplication` confere a unicidade antes de gravar
(no cadastro e na alteração, em que a placa pode mudar, por exemplo na conversão para o
padrão Mercosul), e a restrição `UNIQUE` a garante quando duas requisições gravam a mesma
placa ao mesmo tempo. Um veículo vendido a outro cliente é transferido: só `customer_id`
muda, e as OS já abertas continuam com o `customer_id` do atendimento. Um veículo que
aparece em alguma OS não pode ser excluído: a aplicação recusa a exclusão com uma
mensagem, e a FK `RESTRICT` de `service_order` cobre a concorrência.

### 3. `repair_job`: serviço do catálogo

| Coluna | Tipo | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | **PK** | Identificador interno do serviço. |
| `name` | `VARCHAR(120)` | `NOT NULL`, único sem diferenciar maiúsculas | Nome do serviço (ex.: "Troca de óleo"), gravado sem espaços nas pontas. |
| `description` | `TEXT` | opcional | Detalhes do que o serviço inclui. |
| `price` | `NUMERIC(10,3)` | `NOT NULL`, `CHECK (price >= 0)` | Preço atual de tabela, em reais. É copiado para a OS quando o serviço é adicionado. |
| `active` | `BOOLEAN` | `NOT NULL DEFAULT true` | Se `false`, o serviço está inativo e não pode ser adicionado a novas OS. As OS que já o têm não mudam. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Data e hora do cadastro. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Data e hora da última alteração. |
| `version` | `BIGINT` | `NOT NULL` | Versão para lock otimista e para identificar registro novo. |

Criada como `repair_service` (`V4`) e renomeada para `repair_job` pela migration `V13`
(issue #20), junto com a entidade `RepairJob`: o nome `RepairService` geraria classes
como `RepairServiceService`, confundindo o conceito de negócio com os Services
(ADR-0016).

Restrições da tabela:

- `CHECK (price >= 0)`.
- Índice único `uq_repair_job_name` em `lower(name)` (migration `V13`): dois serviços
  não podem ter o mesmo nome, mesmo com maiúsculas diferentes, estejam ativos ou não.
  A `RepairJobApplication` confere a regra antes de gravar, e o índice a garante
  quando duas requisições gravam o mesmo nome ao mesmo tempo.

Um serviço que aparece em alguma OS não pode ser excluído (a FK de
`service_order_service` usa `RESTRICT`). Pedir a exclusão dele o inativa
(`active = false`), e ele pode ser reativado depois. Um serviço que nunca foi usado é
excluído de fato.

### 4. `inventory_item`: peça ou insumo em estoque

| Coluna | Tipo | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | **PK** | Identificador interno do item. |
| `name` | `VARCHAR(120)` | `NOT NULL`, único sem diferenciar maiúsculas | Nome do item (ex.: "Filtro de óleo"), gravado sem espaços nas pontas. |
| `description` | `TEXT` | opcional | Detalhes como especificação, compatibilidade ou fabricante. |
| `type` | `VARCHAR(10)` | `NOT NULL`, `CHECK IN ('PART','SUPPLY')` | `PART` é uma peça e `SUPPLY` é um insumo (ex.: óleo, fluido). |
| `unit_of_measure` | `VARCHAR(10)` | `NOT NULL`, `CHECK IN ('UNIT','LITER','KILOGRAM','METER')` | Unidade em que o item é controlado: unidade, litro, quilograma ou metro. Vale para todas as quantidades e para o preço unitário do item. |
| `unit_price` | `NUMERIC(10,3)` | `NOT NULL`, `CHECK (unit_price >= 0)` | Preço por unidade de medida (ex.: por litro), em reais. É copiado para a OS quando o item é adicionado. |
| `on_hand_quantity` | `NUMERIC(10,3)` | `NOT NULL DEFAULT 0`, `CHECK (on_hand_quantity >= 0)` | Quantidade que existe fisicamente, na unidade de medida do item. Aumenta com a entrada de estoque e diminui quando o item é usado. |
| `reserved_quantity` | `NUMERIC(10,3)` | `NOT NULL DEFAULT 0`, `CHECK (reserved_quantity >= 0)` | Quantidade comprometida com OS em andamento. Aumenta na reserva e diminui no uso ou na liberação. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Data e hora do cadastro. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Data e hora da última alteração. |
| `version` | `BIGINT` | `NOT NULL` | Lock otimista: evita que duas OS reservem o mesmo saldo ao mesmo tempo. |

Restrições da tabela:

- `CHECK (reserved_quantity <= on_hand_quantity)`. A quantidade disponível (em mãos −
  reservada) é calculada e não fica gravada.
- Não há tabela de movimentações: só as quantidades atuais são gravadas (ADR-0009, issue
  #41). O que cada OS reservou, usou ou liberou está em `service_order_inventory_item`.
- Índice único `uq_inventory_item_name` em `lower(name)` (migration `V12`, issue #21):
  dois itens não podem ter o mesmo nome, mesmo com maiúsculas diferentes ("Filtro de
  óleo" e "FILTRO DE ÓLEO"). A `InventoryItemApplication` confere a regra antes de
  gravar, e o índice a garante quando duas requisições gravam o mesmo nome ao mesmo
  tempo.

### 5. `service_order`: ordem de serviço

| Coluna | Tipo | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | **PK** | Identificador da OS. |
| `customer_id` | `UUID` | `NOT NULL`, **FK** → `customer(id)` `RESTRICT` | Cliente atendido. Guarda o dono do veículo no dia da abertura. |
| `vehicle_id` | `UUID` | `NOT NULL`, **FK** → `vehicle(id)` `RESTRICT` | Veículo em que o serviço é feito. |
| `mechanic_id` | `UUID` | nulo, **FK** → `app_user(id)` `RESTRICT` | Mecânico responsável pela OS. Fica nulo enquanto a OS está `RECEIVED` e é preenchido quando o diagnóstico começa: é o funcionário que adicionou o primeiro item à OS ([ADR-0022](adr/0022-diagnostico-iniciado-pelo-primeiro-item.md)). Na fase 1 o papel do funcionário não é conferido. |
| `status` | `VARCHAR(20)` | `NOT NULL`, `CHECK IN ('RECEIVED','IN_DIAGNOSIS','AWAITING_APPROVAL','IN_PROGRESS','FINISHED','DELIVERED')` | Status atual da OS. Só muda pelas políticas do agregado. |
| `notes` | `TEXT` | opcional | Relato do cliente na abertura (ex.: "barulho ao frear"). O domínio aceita até 2000 caracteres. |
| `opened_at` | `TIMESTAMPTZ` | `NOT NULL` | Abertura da OS, quando ela passa a `RECEIVED`. |
| `diagnosis_started_at` | `TIMESTAMPTZ` | nulo | Início do diagnóstico, quando ela passa a `IN_DIAGNOSIS`: o momento em que o primeiro item é adicionado à OS (ADR-0022). |
| `diagnosis_finished_at` | `TIMESTAMPTZ` | nulo | Fim do diagnóstico, quando passa a `AWAITING_APPROVAL` e o orçamento é gerado. |
| `execution_started_at` | `TIMESTAMPTZ` | nulo | Início da execução (`IN_PROGRESS`). Fica nulo se o orçamento for reprovado. |
| `execution_finished_at` | `TIMESTAMPTZ` | nulo | Fim da execução. Junto com o início, alimenta o tempo médio de execução. |
| `finished_at` | `TIMESTAMPTZ` | nulo | Passagem para `FINISHED`, tanto no caminho aprovado quanto no reprovado. |
| `delivered_at` | `TIMESTAMPTZ` | nulo | Entrega do veículo ao cliente (`DELIVERED`). |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Data e hora da última alteração. |
| `version` | `BIGINT` | `NOT NULL` | Versão para lock otimista e para identificar registro novo. |

Restrição da tabela:
`CHECK (execution_finished_at IS NULL OR execution_finished_at >= execution_started_at)`.

Índices:

- `status`, para a fila de OS recebidas;
- `vehicle_id`, para a consulta de status do cliente;
- `customer_id`;
- `mechanic_id`, para listar as OS de cada mecânico;
- `uq_service_order_open_vehicle`: único e parcial, `(vehicle_id) WHERE status <> 'DELIVERED'`
  (migration `V15`, issue #25). Um veículo tem no máximo uma OS em aberto.

A `ServiceOrderApplication` só abre a OS (issue #25) quando o cliente, identificado
pelo documento, e o veículo, identificado pela placa, estão cadastrados, o veículo é
desse cliente e não tem OS em aberto. O índice parcial garante a última regra quando
duas aberturas para o mesmo veículo chegam ao mesmo tempo (409 na API).

O tempo médio de execução (issue #46) é `AVG(execution_finished_at - execution_started_at)`
das OS com `execution_finished_at` no período consultado, em dias no fuso da oficina.
As OS com orçamento reprovado ficam de fora porque essas colunas estão nulas.

### 6. `service_order_service`: serviço incluído na OS

| Coluna | Tipo | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | **PK** | Identificador da linha de serviço dentro da OS. |
| `service_order_id` | `UUID` | `NOT NULL`, **FK** → `service_order(id)` `CASCADE` | OS a que o serviço pertence. |
| `repair_job_id` | `UUID` | `NOT NULL`, **FK** → `repair_job(id)` `RESTRICT` | Serviço do catálogo que foi incluído. |
| `service_name` | `VARCHAR(120)` | `NOT NULL` | Cópia do nome do serviço no momento da inclusão. |
| `unit_price` | `NUMERIC(10,3)` | `NOT NULL`, `CHECK (unit_price >= 0)` | Cópia do preço no momento da inclusão. É o valor usado no orçamento. |
| `quantity` | `INTEGER` | `NOT NULL DEFAULT 1`, `CHECK (quantity > 0)` | Quantas vezes o serviço é feito (ex.: alinhamento em 2 eixos). |
| `requested_by_customer` | `BOOLEAN` | `NOT NULL` | `true` se o cliente pediu o serviço; `false` se o mecânico o encontrou como necessário. |
| `added_at` | `TIMESTAMPTZ` | `NOT NULL` | Data e hora em que o mecânico incluiu o serviço, durante o diagnóstico. |

Restrição da tabela: `UNIQUE (service_order_id, repair_job_id)`. Índice em
`repair_job_id`, usado pelo PostgreSQL ao verificar o `RESTRICT` na exclusão de
um serviço do catálogo.

### 7. `service_order_inventory_item`: peça ou insumo da OS

| Coluna | Tipo | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | **PK** | Identificador da linha de peça ou insumo dentro da OS. |
| `service_order_id` | `UUID` | `NOT NULL`, **FK** → `service_order(id)` `CASCADE` | OS a que o item pertence. |
| `inventory_item_id` | `UUID` | `NOT NULL`, **FK** → `inventory_item(id)` `RESTRICT` | Item do estoque reservado. O `RESTRICT` impede excluir um item que aparece em alguma OS. |
| `item_name` | `VARCHAR(120)` | `NOT NULL` | Cópia do nome do item no momento da primeira reserva (uma nova reserva do mesmo item soma à quantidade e não muda o nome nem o preço). |
| `unit_price` | `NUMERIC(10,3)` | `NOT NULL`, `CHECK (unit_price >= 0)` | Cópia do preço unitário no momento da reserva. É o valor usado no orçamento. |
| `reserved_quantity` | `NUMERIC(10,3)` | `NOT NULL`, `CHECK (reserved_quantity > 0)` | Quantidade reservada para a OS durante o diagnóstico, na unidade de medida do item. Reservar de novo o mesmo item soma a esta quantidade. A reserva aumenta também `inventory_item.reserved_quantity`, na mesma transação (ADR-0024). |
| `used_quantity` | `NUMERIC(10,3)` | nulo | Quantidade de fato usada na execução, só em `USED`. É o valor baixado de `inventory_item.on_hand_quantity`, na mesma transação (ADR-0024); a sobra em relação à reservada volta ao disponível. |
| `usage_status` | `VARCHAR(10)` | `NOT NULL`, `CHECK IN ('RESERVED','USED','RELEASED')` | `RESERVED` = aguardando decisão; `USED` = utilizado; `RELEASED` = não utilizado ou orçamento reprovado. |
| `added_at` | `TIMESTAMPTZ` | `NOT NULL` | Data e hora da reserva. |
| `resolved_at` | `TIMESTAMPTZ` | nulo | Data e hora em que o item foi usado ou teve a reserva liberada. |

Restrições da tabela:

- `UNIQUE (service_order_id, inventory_item_id)`;
- `CHECK (used_quantity IS NULL OR used_quantity BETWEEN 0 AND reserved_quantity)`.

Índice em `inventory_item_id`, usado ao verificar o `RESTRICT` na exclusão de um
item de estoque.

### 8. `quote`: orçamento da OS

| Coluna | Tipo | Restrições | Descrição |
|---|---|---|---|
| `service_order_id` | `UUID` | **PK** e **FK** → `service_order(id)` `CASCADE` | OS do orçamento. Também é a chave, porque cada OS tem no máximo um orçamento. |
| `services_total` | `NUMERIC(10,3)` | `NOT NULL`, `CHECK (services_total >= 0)` | Soma de `unit_price × quantity` dos serviços da OS. |
| `parts_total` | `NUMERIC(10,3)` | `NOT NULL`, `CHECK (parts_total >= 0)` | Soma de `unit_price × reserved_quantity` das peças e insumos da OS. |
| `total_amount` | `NUMERIC(10,3)` | `NOT NULL`, `CHECK (total_amount >= 0)` | Valor total do orçamento (serviços + peças). |
| `status` | `VARCHAR(10)` | `NOT NULL`, `CHECK IN ('PENDING','APPROVED','REJECTED')` | Decisão do cliente: pendente, aprovado ou reprovado. |
| `decision_token_hash` | `CHAR(64)` | `UNIQUE`, nulo | Hash SHA-256 do token de uso único que vai nos links do e-mail. O token em texto nunca é gravado. |
| `generated_at` | `TIMESTAMPTZ` | `NOT NULL` | Data e hora em que o orçamento foi gerado, no fim do diagnóstico. |
| `decided_at` | `TIMESTAMPTZ` | nulo | Data e hora em que o cliente aprovou ou reprovou. |

Restrição da tabela: `CHECK ((status = 'PENDING') = (decided_at IS NULL))`.

Não há tabela de linhas do orçamento. Os serviços e as peças só podem ser
adicionados enquanto a OS está `IN_DIAGNOSIS` e já guardam cópias dos preços. Ao
fim do diagnóstico eles ficam congelados e são as próprias linhas do orçamento; a
tabela `quote` guarda só os totais e a decisão. O token de decisão deixa de valer
quando o `status` sai de `PENDING`.

O `decision_token_hash` não faz parte do domínio: é gravado à parte
(`update_quote_decision_token_hash.sql`) logo depois do fim do diagnóstico, quando o
e-mail do orçamento é enviado, e a gravação do agregado (`upsert_quote.sql`) o
preserva. Fica nulo se o envio falhar antes de o token ser gravado (ADR-0026). Continua gravado depois da decisão: o link usado volta a abrir, só para mostrar a decisão (ADR-0027).

### 9. `service_order_status_history`: histórico de status da OS

| Coluna | Tipo | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | **PK** | Identificador da transição. |
| `service_order_id` | `UUID` | `NOT NULL`, **FK** → `service_order(id)` `CASCADE` | OS cujo status mudou. |
| `from_status` | `VARCHAR(20)` | nulo, `CHECK IN (...)` (mesmos valores de `service_order.status`) | Status anterior. Nulo só na abertura da OS. |
| `to_status` | `VARCHAR(20)` | `NOT NULL`, `CHECK IN (...)` (mesmos valores de `service_order.status`) | Status novo. |
| `changed_at` | `TIMESTAMPTZ` | `NOT NULL` | Data e hora da transição. |
| `changed_by` | `UUID` | nulo, **FK** → `app_user(id)` `RESTRICT` | Usuário que executou o comando que levou à transição. Nulo quando a mudança vem do cliente (decisão do orçamento pelo link do e-mail, [ADR-0010](adr/0010-decisao-do-orcamento-por-email.md)). |

Restrições da tabela:

- `UNIQUE (service_order_id, to_status)`: o fluxo não tem ciclos, então cada
  status é alcançado no máximo uma vez por OS. A restrição também serve de índice
  para buscar o histórico de uma OS;
- `CHECK ((from_status IS NULL) = (to_status = 'RECEIVED'))`: só a abertura não tem
  status anterior.

Uma linha é gravada na mesma transação de cada mudança de status, pelas políticas
do agregado ([ADR-0006](adr/0006-status-da-os-por-politicas.md)). As colunas de
data de `service_order` continuam existindo: o tempo médio de execução e as
consultas usam essas colunas sem precisar juntar com o histórico.

O histórico é a entidade interna `ServiceOrderStatusChange` do agregado `ServiceOrder`
([ADR-0030](adr/0030-historico-de-status-conferido-com-os-marcos.md), issue #35):

- **carregado e gravado com a OS:** o repositório lê as linhas junto com o agregado
  e, ao salvar, insere cada transição com `ON CONFLICT (service_order_id, to_status)
  DO NOTHING`. As linhas nunca são apagadas nem alteradas, ao contrário dos serviços
  e peças da OS, que são regravados a cada salvamento;
- **conferido com os marcos:** o construtor da OS exige uma linha por status
  alcançado, com `changed_at` igual à coluna de data do marco (`opened_at`,
  `diagnosis_started_at`, `diagnosis_finished_at`, `execution_started_at`,
  `finished_at`, `delivered_at`), e cada uma partindo do status anterior;
- **`changed_by`:** o `sub` do JWT de quem executou o comando, que é sempre um
  `app_user`. Só fica nulo na finalização pela reprovação do orçamento, feita pelo
  cliente ([ADR-0027](adr/0027-decisao-do-orcamento-e-reprovacao-finaliza-a-os.md)).

**Sem migração de dados:** a tabela existe desde a `V10`, mas só passou a ser
preenchida na issue #35. Uma OS gravada antes disso não tem histórico e deixa de
carregar, porque o agregado a recusa. Em fase de desenvolvimento, recrie o banco
local (`docker compose down -v`) se ele tiver OS antigas.

### 10. `app_user`: funcionário

Guarda o `Employee` do domínio (atendente, mecânico ou administrador). A tabela não
se chama `employee` por decisão anterior à adoção do termo; o mapper converte a
linha no modelo de domínio.

| Coluna | Tipo | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | **PK** | Identificador do usuário. |
| `username` | `VARCHAR(50)` | `NOT NULL`, `UNIQUE` | Login usado para obter o JWT. |
| `password_hash` | `VARCHAR(100)` | `NOT NULL` | Senha com hash BCrypt. A senha em texto nunca é gravada. |
| `name` | `VARCHAR(150)` | `NOT NULL` | Nome do funcionário. |
| `role` | `VARCHAR(15)` | `NOT NULL`, `CHECK IN ('ATTENDANT','MECHANIC','ADMINISTRATOR')` | Papel do usuário. Vai no token e é usado para autorização. |
| `active` | `BOOLEAN` | `NOT NULL DEFAULT true` | Se `false`, o usuário não consegue fazer login. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Data e hora do cadastro. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Data e hora da última alteração. |

## Ordem das migrations

Uma migration por tabela, na ordem das chaves estrangeiras, seguida das alterações
posteriores:

1. `V1__create_customer.sql`
2. `V2__create_vehicle.sql`
3. `V3__create_app_user.sql` (antes da OS, por causa de `mechanic_id`)
4. `V4__create_repair_service.sql` (tabela renomeada para `repair_job` na `V13`)
5. `V5__create_inventory_item.sql`
6. `V6__create_service_order.sql`
7. `V7__create_service_order_service.sql`
8. `V8__create_service_order_inventory_item.sql`
9. `V9__create_quote.sql`
10. `V10__create_service_order_status_history.sql`
11. `V11__change_money_columns_scale.sql` (colunas de dinheiro passam para
    `NUMERIC(10,3)`, ADR-0015)
12. `V12__add_inventory_item_name_unique_index.sql` (nome da peça/insumo único sem
    diferenciar maiúsculas, issue #21)
13. `V13__rename_repair_service_to_repair_job.sql` (`repair_service` vira `repair_job`
    e `service_order_service.repair_service_id` vira `repair_job_id`; nome do serviço
    único sem diferenciar maiúsculas, issue #20)
14. `V14__make_customer_phone_required.sql` (`customer.phone` passa a `NOT NULL`, issue
    #18)

As migrations rodam ao subir a aplicação (Flyway). O teste `FlywayMigrationsTest`
as aplica num PostgreSQL 18 de verdade, via Testcontainers, e confere que todas
rodaram, que as tabelas acima existem, que as colunas de dinheiro têm a escala
do `Money`, que os nomes da peça/insumo e do serviço são únicos sem diferenciar
maiúsculas e que a OS aponta para `repair_job`. Por isso `./mvnw test` precisa do
Docker em execução.

## Decisões do modelo

Confirmadas em 2026-12-03:

1. **Serviço do catálogo usado em alguma OS:** não pode ser excluído; é inativado
   pela coluna `active` de `repair_job`. Na API (issue #20), o `DELETE` faz isso
   sozinho: exclui o serviço nunca usado e inativa o já usado, respondendo 204 nos
   dois casos; `POST /repair-jobs/{id}/activation` o reativa.
2. **Mecânico responsável:** registrado em `service_order.mechanic_id`, com FK para
   `app_user`. É o funcionário que adiciona o primeiro item à OS, o que inicia o
   diagnóstico (ADR-0022).
3. **Quantidades de estoque em `NUMERIC(10,3)`:** permitem insumos fracionados
   (ex.: 4,5 litros de óleo), com a unidade definida em
   `inventory_item.unit_of_measure`. A quantidade de um serviço na OS continua
   inteira.
4. **Fora do escopo por enquanto:** fila de e-mails a enviar depois do commit
   (*outbox*). O histórico de status, que também estava fora, foi incluído
   (`service_order_status_history`, issue #7).
5. **Primeiro usuário administrador:** criado na inicialização da aplicação, e não
   numa migration, para a senha não ficar versionada. Os dados vêm das variáveis
   `ADMIN_USERNAME`, `ADMIN_PASSWORD` e `ADMIN_NAME` (ver `.env.example`). Ele só é
   criado se ainda não houver nenhum usuário com papel `ADMINISTRATOR`; sem
   `ADMIN_PASSWORD`, nada é criado e a aplicação registra um aviso. Implementação:
   `InitialAdministratorConfig`, em `infrastructure/plugin/config/initialadmin`.
6. **Placa única no sistema todo:** se o veículo for vendido para outro cliente, o
   registro troca de dono (`customer_id` muda); não se cria um registro novo. As OS
   antigas continuam com o dono da época em `service_order.customer_id`.
7. **Dinheiro com 3 casas decimais e moeda no domínio** (issue #13,
   [ADR-0015](adr/0015-valores-monetarios.md)): as colunas de dinheiro são
   `NUMERIC(10,3)`. A moeda só será persistida quando houver um caso de uso que
   grave valores fora de BRL.
