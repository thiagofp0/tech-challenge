# Infos DDD

Resumo dos elementos de DDD levantados no Event Storming ([board no FigJam](https://www.figma.com/board/aNnqaoEU9iidkZAuFfqXqk/Event-Storming---P%C3%B3s-Tech), exportado em `Event Storming - Pós-Tech.pdf`). Os termos seguem a [linguagem ubíqua](linguagem-ubiqua.md).

Os textos dos post-its aparecem como estão no board. A coluna "No código" traz o nome previsto na implementação, que é toda em inglês.

Fluxos do board:

- **OS:** criação e execução da Ordem de Serviço.
- **Acompanhamento:** a visão do cliente sobre a OS.
- **Estoque:** gestão de peças e insumos.

## Domain Events

### Ordem de Serviço: identificação e abertura

| Evento (board) | No código |
|---|---|
| Atendimento foi iniciado | `AttendanceStarted` |
| Cliente identificado | `CustomerIdentified` |
| Cliente não identificado | `CustomerNotFound` |
| Cadastro foi iniciado (cliente) | `CustomerRegistrationStarted` |
| CPF/CNPJ validado | `DocumentValidated` |
| Cliente cadastrado | `CustomerRegistered` |
| Veículo identificado | `VehicleIdentified` |
| Veículo não identificado | `VehicleNotFound` |
| Cadastro foi iniciado (veículo) | `VehicleRegistrationStarted` |
| Placa validada | `LicensePlateValidated` |
| Veículo cadastrado | `VehicleRegistered` |
| OS foi iniciada | `ServiceOrderOpened` |
| Status da OS alterado para Recebida | `ServiceOrderStatusChanged` (`RECEIVED`) |

### Ordem de Serviço: diagnóstico e orçamento

| Evento (board) | No código |
|---|---|
| Diagnóstico iniciado no sistema | `DiagnosisStarted` |
| Status da OS alterado para Em diagnóstico | `ServiceOrderStatusChanged` (`IN_DIAGNOSIS`) |
| Serviço solicitado foi adicionado à OS | `RequestedServiceAdded` |
| Serviço não solicitado adicionado à OS | `UnrequestedServiceAdded` |
| Peça adicionada à OS | `PartAddedToServiceOrder` |
| Diagnóstico finalizado | `DiagnosisFinished` |
| Orçamento gerado (OS passa a Aguardando aprovação) | `QuoteGenerated` + `ServiceOrderStatusChanged` (`AWAITING_APPROVAL`) |
| Notificação enviada / Orçamento recebido por email | `QuoteNotificationSent` |
| Orçamento aprovado / Email respondido confirmando | `QuoteApproved` |
| Orçamento reprovado / Email respondido recusando | `QuoteRejected` |

### Ordem de Serviço: execução, finalização e entrega

| Evento (board) | No código |
|---|---|
| Serviço iniciado no sistema | `ServiceStarted` |
| Status da OS alterado para Em Execução | `ServiceOrderStatusChanged` (`IN_PROGRESS`) |
| Serviço finalizado | `ServiceFinished` |
| Atendimento finalizado (orçamento reprovado) | `AttendanceClosed` |
| Status da OS alterado para Finalizada | `ServiceOrderStatusChanged` (`FINISHED`) |
| Cliente foi notificado via email | `ServiceFinishedNotificationSent` |
| Veículo foi retirado da oficina | `VehiclePickedUp` |
| Veículo sinalizado como entregue | `VehicleDeliveryRegistered` |
| Status da OS alterado para Entregue | `ServiceOrderStatusChanged` (`DELIVERED`) |

### Acompanhamento da OS

| Evento (board) | No código |
|---|---|
| Consultou pelo status da OS realizada na API | `ServiceOrderStatusQueried` |
| Status da OS obtida na API | resposta da consulta (sem evento persistido) |

### Peças e insumos

| Evento (board) | No código |
|---|---|
| Cadastrou peça nova/insumo | `InventoryItemRegistered` |
| Adicionou mais exemplares da peça/insumo no estoque | `StockAdded` |
| Reservou peça para OS em execução | `StockReserved` |
| Utilizou peça/insumo em OS | `InventoryItemUsed` |
| Diminuiu x unidades da peça/insumo no estoque | `StockDeducted` |
| Abdicou da reserva da peça/insumo | `StockReservationReleased` |
| Editou os detalhes da peça/insumo | `InventoryItemUpdated` |
| Excluiu o registro da peça/insumo | `InventoryItemDeleted` |
| Peça foi identificada / Visualizou os detalhes da peça/insumo | consultas (sem evento persistido) |

## Commands

| Comando (board) | Ator | Fluxo |
|---|---|---|
| Inicia atendimento | Cliente | OS |
| Pesquisa cadastro do cliente no sistema | Atendente | OS |
| Inicia cadastro do cliente | Atendente | OS |
| Valida CPF/CNPJ do novo cliente | Sistema (política) | OS |
| Finaliza cadastro do cliente | Atendente | OS |
| Pesquisa placa do veículo na lista de veículos do cliente | Atendente | OS |
| Inicia cadastro do veículo | Atendente | OS |
| Valida placa do veículo | Sistema (política) | OS |
| Finaliza cadastro do veículo | Atendente | OS |
| Inicializa ordem de serviço | Atendente | OS |
| Altera o status da OS para Recebida | Sistema (política) | OS |
| Inicia o diagnóstico no sistema | Mecânico | OS |
| Altera o status da OS para Em diagnóstico | Sistema (política) | OS |
| Adiciona serviço solicitado pelo cliente à OS | Mecânico | OS |
| Adiciona serviço não solicitado pelo cliente à OS | Mecânico | OS |
| Adiciona peça à OS (Adiciona peça/insumo à OS) | Mecânico | OS, Estoque |
| Finaliza o diagnóstico no sistema | Mecânico | OS |
| Muda status para Aguardando aprovação e Gera orçamento | Sistema (política) | OS |
| Envia notificação via email | Sistema (política) | OS, Acompanhamento |
| Avalia o orçamento da OS e responde o email com a decisão | Cliente | OS, Acompanhamento |
| Inicia serviço no sistema | Mecânico | OS |
| Muda status da OS para Em execução | Sistema (política) | OS |
| Finaliza o serviço no veículo | Mecânico | OS |
| Finaliza o atendimento e libera o veículo para entrega | Atendente | OS |
| Muda status da OS para Finalizada | Sistema (política) | OS |
| Envia email avisando que foi finalizado o serviço | Sistema (política) | OS, Acompanhamento |
| Busca o veículo na oficina | Cliente | OS |
| Sinaliza que veículo foi entregue no sistema | Atendente | OS |
| Alterar status para Entregue | Sistema (política) | OS |
| Consulta pelo status da OS na API informando CPF/CNPJ e placa | Cliente | Acompanhamento |
| Retornar o status atual da OS | Sistema (política) | Acompanhamento |
| Cadastrar nova peça/insumo | Administrador | Estoque |
| Adicionar mais exemplares do item no estoque | Administrador | Estoque |
| Utiliza peça/insumo na OS | Mecânico | Estoque |
| Não Utiliza peça/insumo na OS | Mecânico | Estoque |
| Subtrai a quantidade utilizada na OS do estoque | Sistema (política) | Estoque |
| Identifica a peça/insumo no sistema | Administrador | Estoque |
| Visualiza os detalhes do item | Administrador | Estoque |
| Altera os detalhes da peça/insumo | Administrador | Estoque |
| Exclui o cadastro do item | Administrador | Estoque |

Além do board, o desafio exige o CRUD de clientes, veículos, serviços do catálogo e peças/insumos, a listagem e o detalhamento de OS, e o cálculo do tempo médio de execução. Esses comandos administrativos ficam atrás de autenticação JWT.

## Atores

- **Cliente:** inicia o atendimento, avalia o orçamento respondendo ao e-mail, consulta o status da OS pela API (informando CPF/CNPJ e placa) e retira o veículo.
- **Atendente:** identifica ou cadastra o cliente e o veículo, abre a OS, finaliza o atendimento quando o orçamento é reprovado e registra a entrega.
- **Mecânico:** escolhe a OS na fila de recebidas, faz o diagnóstico (adiciona serviços e peças), executa o serviço e informa se cada peça reservada foi usada ou não.
- **Administrador:** gerencia o cadastro e o estoque de peças/insumos.
- **Provedor de serviço de e-mail (sistema externo):** envia as notificações (orçamento e serviço finalizado) e recebe a resposta do cliente ao orçamento.

## Políticas e regras de negócio

### Políticas reativas (evento → comando)

| Quando... | Então... |
|---|---|
| Cadastro de cliente é iniciado | valida o CPF/CNPJ antes de concluir o cadastro |
| Cadastro de veículo é iniciado | valida a placa antes de concluir o cadastro |
| A OS é iniciada | status passa a **Recebida** |
| O diagnóstico é iniciado | status passa a **Em diagnóstico** |
| O diagnóstico é finalizado | status passa a **Aguardando aprovação** e o orçamento é gerado a partir dos serviços e peças da OS (mesma transação) |
| O orçamento é gerado | o cliente recebe e-mail com o orçamento, solicitando aprovação |
| O serviço é iniciado | status passa a **Em execução** |
| O serviço é finalizado | status passa a **Finalizada** |
| O atendimento é finalizado após reprovação | status passa a **Finalizada**, sem execução |
| A OS fica Finalizada (por qualquer caminho) | o cliente recebe e-mail avisando que o veículo pode ser retirado |
| O veículo é retirado e a entrega é registrada | status passa a **Entregue** |
| Uma peça é adicionada à OS | a quantidade é **reservada**, sem baixar o estoque |
| Uma peça reservada é utilizada | a quantidade utilizada é **baixada** do estoque |
| Uma peça reservada não é utilizada | a reserva é **liberada** e o item volta a ficar disponível |
| Chega uma consulta de status | retorna o status atual da OS |

### Invariantes e regras

- **OS só com cliente e veículo identificados:** a OS só é aberta depois que o cliente foi identificado (ou cadastrado) pelo CPF/CNPJ e o veículo foi identificado (ou cadastrado) na lista de veículos desse cliente.
- **Transições de status controladas:** a sequência válida é Recebida → Em diagnóstico → Aguardando aprovação → Em execução → Finalizada → Entregue. Na reprovação, a OS vai de Aguardando aprovação direto para Finalizada. O status nunca é alterado diretamente por um cliente da API; ele muda só como reação a eventos.
- **Itens só no diagnóstico:** serviços solicitados, serviços não solicitados e peças só podem ser adicionados com a OS "Em diagnóstico".
- **Orçamento automático:** o valor é calculado a partir dos serviços e peças da OS. A aprovação ou reprovação fica registrada.
- **Estoque disponível:** disponível = em estoque − reservado. Não se reserva mais do que o disponível.
- **Reprovação libera reservas:** sem execução, as peças reservadas para a OS voltam à disponibilidade.
- **Consulta do cliente com CPF/CNPJ e placa:** a consulta não usa JWT. O cliente informa os dois dados, ambos validados com as regras do cadastro, e só é atendido se a placa for de um veículo desse cliente. Qualquer divergência recebe a mesma resposta de "não encontrado".
- **Segurança:** as APIs administrativas exigem autenticação JWT.

## Agregados

| Agregado | Raiz (código) | Conteúdo | Referências externas (por id) |
|---|---|---|---|
| Cliente | `Customer` | dados do cliente, documento (`documentType` + `documentNumber`), e-mail | — |
| Veículo | `Vehicle` | placa, marca, modelo, ano | `Customer` |
| Ordem de Serviço | `ServiceOrder` | status, histórico de status, mecânico responsável, serviços (solicitados e não solicitados), peças/insumos, orçamento | `Customer`, `Vehicle`, `RepairJob`, `InventoryItem`, mecânico (usuário interno) |
| Peça/Insumo | `InventoryItem` | tipo (`PART`/`SUPPLY`), unidade de medida, preço, quantidade em estoque, quantidade reservada | — |
| Serviço do catálogo | `RepairJob` | nome (único sem diferenciar maiúsculas), descrição, preço de tabela, ativo/inativo | — |

A **Ordem de Serviço** é o agregado central: ela concentra as regras de transição de status e de geração do orçamento. A reserva e a baixa de estoque são do **InventoryItem**, que reage aos eventos da OS. Assim, cada transação altera um agregado só, e a consistência entre os dois é garantida pelas políticas.

## Entidades

| Entidade | No código | Agregado | Identidade |
|---|---|---|---|
| Cliente | `Customer` | Cliente (raiz) | id; único por `documentType` + `documentNumber` |
| Veículo | `Vehicle` | Veículo (raiz) | id; único por `LicensePlate` |
| Ordem de Serviço | `ServiceOrder` | OS (raiz) | id |
| Serviço da OS | `ServiceOrderService` | OS | id; aponta para o `RepairJob` e indica se foi solicitado ou não pelo cliente |
| Peça/Insumo da OS | `ServiceOrderPart` | OS | id; aponta para o `InventoryItem`, com quantidade e situação (reservada, utilizada, liberada) |
| Orçamento | `Quote` | OS | id; itens, total e decisão (pendente, aprovado, reprovado) |
| Peça/Insumo | `InventoryItem` | Peça/Insumo (raiz) | id |
| Serviço do catálogo | `RepairJob` | Serviço (raiz) | id |

## Objetos de valor

| Objeto de valor | No código | Regras |
|---|---|---|
| Número do documento | `documentNumber` | CPF (11 dígitos) ou CNPJ (14 caracteres), conforme o `documentType`, com validação dos dígitos verificadores; guardado sem máscara |
| Tipo de documento | `DocumentType` (enum) | `CPF`, `CNPJ` |
| Placa | `LicensePlate` | formato antigo (`AAA9999`) ou Mercosul (`AAA9A99`); normalizado em maiúsculas, sem hífen |
| Dinheiro | `Money` | valor decimal não negativo, em BRL; usado em preços e no total do orçamento |
| E-mail | `Email` | formato válido; destino das notificações |
| Quantidade | `Quantity` | decimal não negativo, com até 3 casas, na unidade de medida do item; usada em estoque, reserva e uso |
| Unidade de medida | `UnitOfMeasure` (enum) | `UNIT`, `LITER`, `KILOGRAM`, `METER` |
| Dados do veículo | marca, modelo e ano em `Vehicle` | ano dentro de um intervalo válido |
| Mudança de status | `StatusChange` | status + data/hora; forma o histórico da OS e permite calcular o tempo médio de execução (de Em execução até Finalizada) |
| Status da OS | `ServiceOrderStatus` (enum) | `RECEIVED`, `IN_DIAGNOSIS`, `AWAITING_APPROVAL`, `IN_PROGRESS`, `FINISHED`, `DELIVERED` |
| Tipo de item | `InventoryItemType` (enum) | `PART`, `SUPPLY` |
| Decisão do orçamento | `QuoteStatus` (enum) | `PENDING`, `APPROVED`, `REJECTED` |

## Bounded Contexts

A aplicação é um monólito. Os contextos abaixo são fronteiras lógicas do domínio: no código, os pacotes seguem a divisão técnica da arquitetura hexagonal (`core` / `infrastructure`), não uma pasta por contexto.

| Contexto | Tipo | Responsabilidade | Agregados |
|---|---|---|---|
| **Atendimento (Cadastro)** | Suporte | identificação e cadastro de clientes e veículos, validação de CPF/CNPJ e placa | `Customer`, `Vehicle` |
| **Ordem de Serviço** | Núcleo (core) | ciclo de vida da OS, diagnóstico, orçamento, aprovação, execução, entrega e consulta de status pelo cliente | `ServiceOrder`, `RepairJob` |
| **Estoque** | Suporte | cadastro de peças/insumos, entrada, reserva, baixa e liberação de estoque | `InventoryItem` |
| **Notificação** | Genérico | envio de e-mails ao cliente e recebimento da resposta ao orçamento, pelo provedor de e-mail | — (adaptador externo) |

### Relações entre contextos

- **Atendimento → Ordem de Serviço:** a OS só é aberta com um cliente e um veículo identificados no Atendimento. A OS guarda apenas as referências por id.
- **Ordem de Serviço → Estoque:** adicionar uma peça na OS gera uma reserva. Usar ou não a peça gera a baixa ou a liberação. A comunicação é feita por eventos de domínio.
- **Ordem de Serviço → Notificação:** os eventos "orçamento gerado" e "OS finalizada" disparam e-mails.
- **Notificação → Ordem de Serviço:** a resposta do cliente ao e-mail vira o comando de aprovar ou reprovar o orçamento. O provedor de e-mail é isolado por uma porta, como uma camada anticorrupção.
