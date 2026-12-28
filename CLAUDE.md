# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Tech Challenge (Phase 1) backend for an auto repair shop: customers, vehicles, service orders, quotes and parts inventory. Java 25, Spring Boot 4.2, Spring Data JDBC (not JPA), Flyway, Spring Security OAuth2 resource server (app-issued JWT, see [ADR-0008](docs/adr/0008-jwt-nas-apis-administrativas.md)), springdoc OpenAPI, Lombok. The project is at skeleton stage: only `AutorepairApplication` exists under `com.techchallenge.autorepair`.

The domain is defined in [docs/ddd/linguagem-ubiqua.md](docs/ddd/linguagem-ubiqua.md) (ubiquitous language, business policies, read models) and in the Event Storming board ([FigJam](https://www.figma.com/board/aNnqaoEU9iidkZAuFfqXqk/Event-Storming---P%C3%B3s-Tech), exported to [docs/ddd/Event Storming - Pós-Tech.pdf](docs/ddd/Event%20Storming%20-%20Pós-Tech.pdf)). The challenge statement is [docs/ddd/Fase 1 - Tech Challenge.pdf](docs/ddd/Fase%201%20-%20Tech%20Challenge.pdf). Read the glossary and the "Domain flows" section below before modeling anything.

## Commands

On Windows use `mvnw.cmd` (or `./mvnw` from Git Bash).

```bash
./mvnw compile                                   # build
./mvnw test                                      # all tests
./mvnw test -Dtest=AutorepairApplicationTests     # single test class
./mvnw test -Dtest=SomeTest#someMethod            # single test method
./mvnw verify                                    # tests + JaCoCo report + coverage check
./mvnw spring-boot:run                           # run the app
```

`spring-boot-docker-compose` starts the services in `docker-compose.yml` automatically on `spring-boot:run`. It defines a PostgreSQL 18 service (credentials from `POSTGRES_*` env vars or a non-versioned `.env`, with dev defaults), a Mailpit service (SMTP on port 1025, inbox UI at http://localhost:8025; it keeps the e-mails without delivering them, [ADR-0026](docs/adr/0026-envio-do-orcamento-por-email.md)) and the `app` service built from the multi-stage `Dockerfile`. `docker compose up --build` starts all three (the app waits for the database healthcheck); on `spring-boot:run` only `postgres` and `mailpit` are started (`spring.docker.compose.start.arguments` in `application.yaml`). Docker Desktop must be running. Every environment variable (database, port, initial admin, `JWT_SECRET`/`JWT_EXPIRATION`, `APP_PUBLIC_URL`, `MAIL_*`) is documented in the versioned `.env.example`: copy it to `.env`. A new variable goes into `.env.example` in the same change; secrets (`.env*`, keys, keystores) are git-ignored and never committed. Flyway migrations go in `src/main/resources/db/migration` (data model in [docs/modelo-de-dados.md](docs/modelo-de-dados.md)).

Tests that need a database import `PostgresTestcontainersConfig` (test sources, `infrastructure/plugin/config/database`), which starts a `postgres:18-alpine` container via Testcontainers and applies the migrations. One container with one database serves every Spring context of the run, so each test creates its own data with random names, documents and plates and never assumes empty tables; `FlywayMigrationsTest` checks they all run. So `./mvnw test` also needs Docker running.

Test in proportion to the change: while working, compile and run only the affected test classes (`-Dtest=...`), leaving out the ones that need Docker when the change does not touch them. Run the whole suite (`./mvnw verify`) once, before pushing; the CI repeats it on the PR.

Coverage is measured by JaCoCo ([ADR-0013](docs/adr/0013-cobertura-de-testes-com-jacoco.md)): `./mvnw verify` writes the report to `target/site/jacoco/index.html` and fails the build if `core` (the critical domains: `domain`, `application`, `services`) has less than 80% line or branch coverage. New code in `core` therefore needs unit tests, use cases included.

CI runs on GitHub Actions ([ADR-0014](docs/adr/0014-pipeline-de-ci.md)): `.github/workflows/ci.yml` runs `./mvnw verify` on every PR to `main` (and on pushes to `main`), publishes the JaCoCo report as the `jacoco-report` artifact and writes the `core` coverage to the job summary. Its `build` job is a required check on `main`, which also requires the PR branch to be up to date; renaming the job breaks the branch protection. Keep `mvnw` committed as executable (`100755`).

## Conventions

- **All code is in English**: packages, classes, methods, variables, DB tables/columns, migration names, enum values. Conversation and documentation (`linguagem-ubiqua.md`, etc.) stay in Portuguese.
- Adopted glossary (PT → EN):

  | Portuguese | English |
  |---|---|
  | Cliente | `Customer` |
  | Veículo | `Vehicle` |
  | Ordem de Serviço (OS) | `ServiceOrder` (status `ServiceOrderStatus`; opened by `ServiceOrder.open(...)` as `RECEIVED`) |
  | Inicialização da OS | `ServiceOrderApplication.openServiceOrder(OpenServiceOrderCommand)`: customer by `CustomerDocument` + vehicle by `LicensePlate` (`POST /service-orders`) |
  | Ação na OS | `ServiceOrderAction` (enum in `core/domain/enums`): each command that moves the order (`ADD_REQUESTED_REPAIR_JOB`, `ADD_UNREQUESTED_REPAIR_JOB`, `ADD_INVENTORY_ITEM`, `FINISH_DIAGNOSIS`, `START_EXECUTION`, `USE_INVENTORY_ITEM`, `RELEASE_INVENTORY_ITEM_RESERVATION`, `FINISH_EXECUTION`, `DELIVER_VEHICLE`) with the statuses it may start from (`isAllowedFrom`) and the status it leads to; the single table of the state machine |
  | Status resultante da ação | `ServiceOrderAction.getResultingStatus()`: the policy of the action (issue #34); the Application always takes the new status from it, never from the caller. Only `decideQuote` picks the status itself, since it depends on the decision (ADR-0027). `ArchitectureTest` forbids `ServiceOrderStatus` in `*RequestModel`s and Command Objects |
  | Transição inválida | `InvalidServiceOrderTransitionException` (subclass of `DomainException`, 422): thrown by the Application of the phase (`ServiceOrderTransitionRules.requireAllowed`) when the action cannot start from the current status; the message names the action and the status (`ServiceOrderStatus.getDescription()`, Portuguese) plus a hint, and the `ProblemDetail` carries `currentStatus` and `attemptedAction` (issue #33, ADR-0011) |
  | Transição de status / Histórico de status da OS | internal entity `ServiceOrderStatusChange` (`fromStatus`, `toStatus`, `changedAt`, `changedBy`; table `service_order_status_history`), list `ServiceOrder.getStatusHistory()` and `statusHistory` in the API response (issue #35, [ADR-0030](docs/adr/0030-historico-de-status-conferido-com-os-marcos.md)). The Application appends one change per status change, with the milestone date and the command's `employeeId` (JWT `sub`; every command that moves the order carries it, opening included); `changedBy` is null only on the customer's rejection. The `ServiceOrder` constructor requires one change per status reached, chained and dated like the milestones; the repository only inserts (`ON CONFLICT DO NOTHING`), never deletes. No backfill: older local orders need a fresh database |
  | OS em aberto | open service order (`hasOpenServiceOrder`): status other than `DELIVERED`; at most one per vehicle |
  | Serviço na OS (solicitado / não solicitado) | internal entity `ServiceOrderRepairJob` (table `service_order_service`; `requestedByCustomer`), added by `DiagnosisApplication.addRequestedRepairJob(AddRequestedRepairJobCommand)` / `addUnrequestedRepairJob(AddUnrequestedRepairJobCommand)` (`POST /service-orders/{id}/requested-repair-jobs` / `unrequested-repair-jobs`) |
  | Início do diagnóstico | no command of its own: the first item added to a `RECEIVED` order starts it (`IN_DIAGNOSIS`, mechanic = the employee who added it; [ADR-0022](docs/adr/0022-diagnostico-iniciado-pelo-primeiro-item.md)) |
  | Peça/Insumo na OS | internal entity `ServiceOrderInventoryItem`, with `InventoryItemUsageStatus` (`RESERVED` / `USED` / `RELEASED`); added by `DiagnosisApplication.addInventoryItem(AddInventoryItemCommand)` (`POST /service-orders/{id}/inventory-items`), which reserves stock and saves the order and the item in one transaction |
  | Falta de estoque | `InsufficientStockException` (subclass of `DomainException`, 422): thrown by `addInventoryItem` when the requested quantity is greater than the available one; nothing is reserved (no partial reservation) and the order does not change. The `ProblemDetail` carries `inventoryItemId`, `requestedQuantity` and `availableQuantity`. No minimum stock or low-stock alert in phase 1 (issue #43, ADR-0009) |
  | Utilização de peça/insumo | `ExecutionApplication.useInventoryItem(UseInventoryItemCommand)` (`POST /service-orders/{id}/inventory-items/{inventoryItemId}/usage`, `usedQuantity`): only from `IN_PROGRESS` and for a line still `RESERVED`; the line becomes `USED`, on hand decreases by the used quantity (at most the reserved one) and the whole reservation of the line ends, so the leftover becomes available, in one transaction; status and quote do not change ([ADR-0009](docs/adr/0009-reserva-e-baixa-de-estoque.md)) |
  | Abdicação da reserva (não utiliza) | `ExecutionApplication.releaseInventoryItemReservation(ReleaseInventoryItemReservationCommand)` (`POST /service-orders/{id}/inventory-items/{inventoryItemId}/release`): same conditions; the line becomes `RELEASED` and the stock reservation is released, on hand unchanged |
  | Fim do diagnóstico | `DiagnosisApplication.finishDiagnosis(FinishDiagnosisCommand)` → `FinishDiagnosisResult` (`POST /service-orders/{id}/diagnosis/finish`): only from `IN_DIAGNOSIS`; sets `AWAITING_APPROVAL` and generates the quote in the same save, then e-mails the quote |
  | Notificação do orçamento | `CustomerNotificationService.sendQuoteForApproval(...)` (`CustomerNotificationServiceImpl`, `EmailClient`), called by `CustomerNotificationApplication.sendQuoteForApproval` reacting to `QuoteGenerated` after the save ([ADR-0031](docs/adr/0031-eventos-de-dominio-da-os.md)); a failure is logged and does not undo the diagnosis ([ADR-0026](docs/adr/0026-envio-do-orcamento-por-email.md)) |
  | Notificação de OS finalizada | `CustomerNotificationService.notifyServiceOrderFinished(...)`: "vehicle ready for pickup" e-mail when the order reaches `FINISHED` (says the service was not done if the quote was rejected). Sent by `CustomerNotificationApplication.notifyServiceOrderFinished` reacting to `ServiceOrderStatusChanged` to `FINISHED` after the save, so both paths (the rejection in `decideQuote` and `finishExecution`) send it; a failure is logged and does not undo the finishing (ADR-0026, ADR-0031) |
  | Evento de domínio | record in `core/domain/events` implementing `DomainEvent` (`core/domain/base/events`): `ServiceOrderOpened`, `RequestedRepairJobAdded`, `UnrequestedRepairJobAdded`, `InventoryItemReserved`, `InventoryItemUsed`, `InventoryItemStockDeducted` (its aggregate is the `InventoryItem`), `InventoryItemReservationReleased`, `DiagnosisFinished`, `QuoteGenerated`, `QuoteApproved`, `QuoteRejected`, `ExecutionStarted`, `ExecutionFinished`, `VehicleDelivered`, `ServiceOrderStatusChanged` (one per new status history entry). Built by the Application of each command and published through `DomainEventService.publish(...)` only after the save; a failed command publishes nothing ([ADR-0031](docs/adr/0031-eventos-de-dominio-da-os.md)) |
  | Política | a rule reacting to an event: the status changes stay in the command and its transaction (ADR-0006); the customer notifications are the use cases of `CustomerNotificationApplication`, whose input is the event, wired by `CustomerNotificationListener`. `publish` returns whether every reacting policy was fulfilled (`quoteEmailSent`, `customerNotified`) |
  | Início da execução (início do serviço) | `ExecutionApplication.startExecution(StartExecutionCommand)` (`POST /service-orders/{id}/execution/start`): only from `AWAITING_APPROVAL` with the quote `APPROVED`; sets `IN_PROGRESS` and `executionStartedAt`; reservations are kept |
  | Fim da execução (finalização do serviço) | `ExecutionApplication.finishExecution(FinishExecutionCommand)` → `FinishExecutionResult` (`POST /service-orders/{id}/execution/finish`): only from `IN_PROGRESS`; sets `FINISHED` (`executionFinishedAt` = `finishedAt`), releases the lines still `RESERVED` and their stock in one transaction ([ADR-0028](docs/adr/0028-fim-da-execucao-libera-reservas-nao-utilizadas.md)), then the finished-order e-mail |
  | Entrega do veículo | `ServiceOrderApplication.deliverVehicle(DeliverVehicleCommand)` (`POST /service-orders/{id}/delivery`): only from `FINISHED`; sets `DELIVERED` (final) and `deliveredAt`; the vehicle may then get a new order |
  | Listagem de OS / Listagem de OS Recebidas | `ServiceOrderApplication.searchServiceOrders(SearchServiceOrdersCommand)` → `Page<ServiceOrderSummaryResult>` (read model in `core/domain/results`, projection without loading the aggregate; `GET /service-orders?status=&customerId=&vehicleId=&page=&size=`, issue #36): oldest first (`opened_at`, then `id`), every filter optional and combinable (a filter not sent or blank is disregarded; with none, all orders, paged); the mechanic's queue is `status=RECEIVED`. The command carries the status filter as names (`Set<String>`, converted by `ServiceOrderStatus.fromName` in the Application), because `ArchitectureTest` forbids `ServiceOrderStatus` in Command Objects; an unknown customer or vehicle in the filter is a 404 |
  | Detalhe da OS | `ServiceOrderApplication.viewServiceOrderDetails(ViewServiceOrderDetailsCommand)` (`GET /service-orders/{id}`): the whole order (lines, quote, status history) |
  | Tempo médio de execução | `ExecutionApplication.calculateAverageExecutionTime(CalculateAverageExecutionTimeCommand)` → `AverageExecutionTimeResult` (`GET /service-orders/average-execution-time?startDate=&endDate=`, average in hours with 2 decimal places; issues #46 and #47): average per order of the elapsed time from `executionStartedAt` to `executionFinishedAt` (milestone columns, equal to the status history, ADR-0030), for the orders whose execution finished in the `Period`; with no order, the average is null and `serviceOrderCount` is 0 |
  | Período | value object `Period`: optional `startDate` and `endDate`, whole days, both included, in the shop time zone (`Period.SHOP_ZONE`) |
  | Consulta de Status (acompanhamento da OS pelo cliente) | `ServiceOrderApplication.checkServiceOrderStatus(CheckServiceOrderStatusCommand)` (`CustomerDocument` + `LicensePlate`) → the orders of that vehicle served for that customer, newest first (`POST /service-order-tracking`, public, no JWT: `ServiceOrderTrackingSecurityConfig`; issue #37, [ADR-0007](docs/adr/0007-consulta-de-status-pelo-cliente.md)). Unknown document, unknown plate and a plate of another customer get the same 404; the response (`ServiceOrderTrackingResponseModel`) carries status, milestone dates, quote and history, never employee ids |
  | Token / link de decisão | quote decision token (`QuoteDecisionTokens`: 256-bit, only its SHA-256 hash in `quote.decision_token_hash`); link `{APP_PUBLIC_URL}/quote-decisions/{token}?decision=APPROVED\|REJECTED`, GET only confirms, the POST decides; looked up by hash (`ServiceOrderService.findServiceOrderIdByQuoteDecisionToken`) |
  | Decisão do orçamento (aprovação / reprovação) | `QuoteApplication.decideQuote(DecideQuoteCommand)`; the confirmation page reads `reviewQuote(ReviewQuoteCommand)` → `QuoteReviewResult`. Public Thymeleaf pages in `QuoteDecisionController` (no JWT, `QuoteDecisionSecurityConfig`). Approved: quote `APPROVED`, order stays `AWAITING_APPROVAL`; rejected: reservations released and order `FINISHED` in one transaction, then the finished-order e-mail ([ADR-0027](docs/adr/0027-decisao-do-orcamento-e-reprovacao-finaliza-a-os.md)) |
  | Orçamento | `Quote` (internal entity, identity = the order's id), with `QuoteStatus` (`PENDING` / `APPROVED` / `REJECTED`); generated by `Quote.generate(...)` from the order's lines |
  | Preço congelado | the price copied onto each order line when the item is added; the quote uses it, not the current catalog/stock price ([ADR-0025](docs/adr/0025-preco-congelado-na-inclusao-do-item.md)) |
  | Peça/Insumo | `InventoryItem` (type `InventoryItemType`: `PART` / `SUPPLY`) |
  | Unidade de medida | `UnitOfMeasure` (`UNIT` / `LITER` / `KILOGRAM` / `METER`; `UNIT` only whole quantities) |
  | Quantidade (em mãos, reservada, disponível) | value object `Quantity` (3 decimal places, never negative): `onHandQuantity`, `reservedQuantity`, `availableQuantity`; only the current quantities are stored, there is no stock movement table (ADR-0009, issue #41) |
  | Entrada de estoque | `addStock` (`AddStockCommand`) |
  | Serviço do catálogo | `RepairJob` (table `repair_job`; not `RepairService`, to avoid `RepairServiceService`, [ADR-0021](docs/adr/0021-servico-do-catalogo-como-repair-job.md)) |
  | CPF/CNPJ (documento do cliente) | value object `CustomerDocument` = `documentType` (enum `DocumentType`: `CPF` / `CNPJ`) + `documentNumber` |
  | E-mail do cliente | value object `Email` (domain stored in lowercase) |
  | Telefone do cliente | value object `PhoneNumber` (digits only: DDD + number, optional country code 55) |
  | Placa | `LicensePlate` (unique across the whole system, not only among the customer's vehicles) |
  | Ano do modelo | value object `ModelYear` (1900 up to next year) |
  | Transferência de veículo | `transferVehicle` (`TransferVehicleCommand`): the vehicle changes owner; existing orders keep the customer served in them |
  | Dinheiro | `Money` (3 decimal places, `HALF_EVEN`, `Currency`, BRL by default; [ADR-0015](docs/adr/0015-valores-monetarios.md)) |
  | Funcionário (atendente, mecânico, administrador) | `Employee`, with `EmployeeRole` (`ATTENDANT` / `MECHANIC` / `ADMINISTRATOR`); stored in table `app_user`. The customer is not an employee and has no login |

  Service order status: `RECEIVED → IN_DIAGNOSIS → AWAITING_APPROVAL → IN_PROGRESS → FINISHED → DELIVERED`, plus the rejection branch `AWAITING_APPROVAL → FINISHED` (see below).

- **SQL lives in `.sql` files, never inline in Java.** Each statement gets its own file in a `sql/` folder under `src/main/resources`, mirroring the package of the class that uses it (e.g. a class in `infrastructure/plugin/config/initialadmin` reads `src/main/resources/com/techchallenge/autorepair/infrastructure/plugin/config/initialadmin/sql/insert_app_user.sql`). Load it relative to the class with `SqlFiles.load(TheClass.class, "sql/<file>.sql")` (`infrastructure/plugin/repositories`). Flyway migrations stay in `src/main/resources/db/migration`.
- **API errors are `ProblemDetail` (RFC 9457), with user-facing text in Portuguese** ([ADR-0011](docs/adr/0011-padrao-de-erros-da-api.md)). Business rule violations throw `DomainException` (or a subclass) → 422; missing resources throw `NotFoundException` → 404; a failed employee login throws `InvalidCredentialsException` → 401, with the same message for unknown user, wrong password or inactive employee; all live in `core/domain/exceptions` and their message is shown to the user. Mapping lives in `GlobalExceptionHandler` (`infrastructure/controllers`); Spring MVC error texts in `src/main/resources/messages.properties`; 401/403 in `ProblemDetailSecurityHandler`. The only HTML exception is the customer's quote decision pages, whose errors become an HTML page with the same status in `QuoteDecisionExceptionHandler` ([ADR-0027](docs/adr/0027-decisao-do-orcamento-e-reprovacao-finaliza-a-os.md)); their templates live in `src/main/resources/templates/quote-decision`. Controllers never build error responses themselves.
- **Closed sets of values are domain enums.** Roles, statuses, types and any field with a small fixed set of values are enums in `core/domain/enums` (e.g. `EmployeeRole`, `ServiceOrderStatus`, `DocumentType`). Everywhere else (infrastructure, SQL parameters, mappers) imports the enum from the domain; never repeat the values as string literals or constants.
- **Trivial constructors come from Lombok.** Applications, controllers and `*Impl` classes whose constructor would only assign the `final` fields use `@RequiredArgsConstructor` (the parameters follow the order of the fields). Write the constructor by hand when it does anything else (`@Value`, a computed field, more than one constructor, e.g. `AuthServiceImpl`). Classes with only static methods (mappers, `*Rules`, `SqlFiles`...) use `@NoArgsConstructor(access = AccessLevel.PRIVATE)`, always with the private access, so they cannot be instantiated; do not use `@UtilityClass`. Never use `@NoArgsConstructor`, `@AllArgsConstructor` or `@RequiredArgsConstructor` on entities, value objects or Command Objects: their constructor validates the state (ADR-0019).

## Domain-Driven Design (mandatory)

Everything developed in this repository must follow Domain-Driven Design ([ADR-0012](docs/adr/0012-domain-driven-design.md)). Before writing code, identify which aggregate, commands, events and policies of the "Domain flows" below the change touches. If a change cannot be placed in the model, stop and ask; do not work around the model.

- **Ubiquitous language.** Class, method, event and endpoint names come from [docs/ddd/linguagem-ubiqua.md](docs/ddd/linguagem-ubiqua.md) and the board, translated with the glossary above. Application methods and Commands are named after the business command, not CRUD verbs (`DiagnosisApplication.addRequestedRepairJob(AddRequestedRepairJobCommand)`, `InventoryItemApplication.addStock(AddStockCommand)`, not `setStatus(...)`/`update(...)`). A new business term goes into `linguagem-ubiqua.md` (and the glossary, if it needs a translation) in the same change.
- **Aggregates** are `Customer`, `Vehicle`, `ServiceOrder`, `InventoryItem` and `RepairJob` (the service catalog, outside the three board flows). Only the root is accessed from outside: internal entities (the order's services, parts, `Quote` and status history) are never loaded, saved or referenced on their own; they exist only inside the root, whose constructor validates the whole aggregate. Other aggregates are referenced **by id only**. Entities (objects with identity, equal by id: aggregate roots and internal entities) live in `core/domain/entities`. One repository port per aggregate root, which loads and saves the whole aggregate ([ADR-0003](docs/adr/0003-spring-data-jdbc.md)). Repository ports live in `core/repositories`; every class implementing one of them ends in `Impl` (e.g. `JdbcEmployeeRepositoryImpl` in `infrastructure/plugin/repositories`).
- **Domain objects are always valid and have no operations** ([ADR-0019](docs/adr/0019-entidades-sem-operacoes.md)). Each entity, aggregate and value object validates its own state in its constructor or static factory and throws `DomainException` if the rules are not met (required data, sizes, invariants of the state itself, e.g. reserved ≤ on hand). Entities are immutable: all fields `final`, no setters, no business operations (`addStock`, `startDiagnosis`, …), unmodifiable views of internal collections. They may have the factory of the initial state (`InventoryItem.register(...)`) and small read-only helpers about their own state (`getAvailableQuantity()`, `hasReservations()`). Every operation goes Command → Application → Service: the **Command** validates only what is in the request; the **Application** gets the current data through the Service, checks the transition rules (e.g. the unit of measure only changes without stock) and the context rules (existence, uniqueness, the state of another object), then builds a **new instance** with the resulting state, which the constructor validates again; the **Service** persists it. On domain models do not use Lombok `@Data`/`@Setter` (or `@Builder` that bypasses validation); `@Getter` is fine.
- **Value objects** (`core/domain/valueobjects`) for concepts defined by their value: `Money`, `LicensePlate`, the customer document (`documentType` + `documentNumber`), quantities, e-mail, etc. They are immutable (prefer `record`), validate themselves on creation (CPF/CNPJ and plate rules live there) and compare by value. Avoid primitive obsession: do not pass these around as `String`/`BigDecimal`/`int` inside `core`.
- **Business concepts vs. support mechanisms.** `entities`, `valueobjects` and `enums` hold only concepts of the ubiquitous language (things with a counterpart in the real world). Mechanisms that only organize or support those objects live in `core/domain/base`, in a subfolder named after the mechanism: `base/query/pagination` (`Pagination`, `Page`, [ADR-0018](docs/adr/0018-paginacao-das-listagens.md)), `base/events` (`DomainEvent`, the base type of the domain events, [ADR-0031](docs/adr/0031-eventos-de-dominio-da-os.md)). `base` has no business rules and no Spring. There is no `utils` folder: a business rule belongs in the Application (transitions and context), in `core/domain/rules` when more than one Application uses it (ADR-0033), or in the constructor of the entity or value object (validity of the state).
- **Domain events and policies.** Board events are records in `core/domain/events`, named in the past tense (`DiagnosisFinished`, `QuoteGenerated`, `InventoryItemReserved`). The Application builds the events of each command and publishes them through `DomainEventService` only after the save (after the commit), synchronously and in memory (`DomainEventServiceImpl` with Spring's `ApplicationEventPublisher`, in `infrastructure/plugin/events`; [ADR-0031](docs/adr/0031-eventos-de-dominio-da-os.md)). Status changes are the policy of each action (`ServiceOrderAction`, [ADR-0006](docs/adr/0006-status-da-os-por-politicas.md)) and stay in the command's transaction; no API or use case sets a status directly. External effects (customer e-mails) are use cases of `CustomerNotificationApplication` reacting to the events; a new board event is a new record published by the command that causes it.
- **Applications and Services** ([ADR-0016](docs/adr/0016-applications-e-services-no-core.md)). This rule is essential.
  - **Applications are for validating business rules.** An Application (`core/application`, suffix `Application`, e.g. `AuthApplication`, `EmployeeApplication`) is the use case of a command and keeps only the abstract part of the rule: it deals with real-world rules and never touches technology. If a rule depends on an external resource, a Service performs that operation. Applications do not receive API or persistence models (they receive a Command Object, see below) and do not call repositories directly. Shape of an Application method:

    ```java
    class RepairJobApplication {
        RepairJob registerRepairJob(RegisterRepairJobCommand command) {
            // 1. the command is already valid; build the other domain objects it needs; each one
            //    (entity, value object) validates its own creation in its constructor and throws DomainException otherwise
            // 2. check the business rules of the command
            // 3. call the Service of the subject for anything that needs an external resource
            //    (e.g. is there already a service with this name?), which calls a boundary in infra
            // 4. call the Service to carry the operation out (persist it in the adopted storage: DB, JSON, ...)
        }
    }
    ```

  - **A Service is the bridge between `core` and `infrastructure`.** It is an interface in `core/services` (suffix `Service`, e.g. `AuthService`) with the technical operations a subject needs, implemented in infrastructure by `<Name>ServiceImpl` (e.g. `AuthServiceImpl` in `infrastructure/plugin/security`). The implementation orchestrates the order of the technical operations of a command (repositories, hashing, tokens, e-mail); the Application calls the Service without knowing those implementation details.
  - **Command Objects are the input of Applications** ([ADR-0017](docs/adr/0017-command-objects.md)). A Command Object (`core/domain/commands/<subject>`, e.g. `commands/inventoryitem`, [ADR-0020](docs/adr/0020-comandos-agrupados-por-assunto.md); named after the business command with suffix `Command`, e.g. `AuthenticateEmployeeCommand`) is an immutable `record` that works like an entity for the request: it has its own construction rules (required fields, sizes, formats, value objects already validated) and throws `DomainException` when they are not met. The controller receives the RequestModel and, **still in the controller, before calling the Application**, maps it to the Command Object through the subject's mapper (`AuthMapper.toCommand(request)`), because an inner layer (`core`) must never call a class from an outer one. The Application then works with the command freely and safely, worrying only about the more complex business rules, never about validating the request input. RequestModels keep their Bean Validation (`@NotBlank`, …: 400 with the `errors` list); the Command enforces its rules again inside `core` so it stays valid when another inbound adapter builds it.
  - **The service order has one Application per phase** ([ADR-0032](docs/adr/0032-applications-da-os-por-fase.md)): `ServiceOrderApplication` (opening, delivery, listing, detail, status query), `DiagnosisApplication` (adding items, end of the diagnosis), `QuoteApplication` (customer's review and decision) and `ExecutionApplication` (start, use/release of parts, finish). A new command goes into the Application of its phase; an Application never calls another. The rules they share are in `core/domain/rules`.
  - **`core/application` holds only Applications** ([ADR-0033](docs/adr/0033-core-application-so-com-applications.md), checked by `ArchitectureTest`). What an Application returns, when it is not an entity, is a record in `core/domain/results` (suffix `Result`, read models included). A rule used by more than one Application is a pure function in `core/domain/rules` (suffix `Rules`: `ServiceOrderTransitionRules`, `InventoryReservationRules`), without Services: fetching and saving stay in the Application.
  - Applications have no Spring annotations; they are registered as beans in `infrastructure/plugin/config/core/CoreConfig`.
  - Controllers, mappers and repositories contain no business logic.
- **Transactions.** Prefer changing one aggregate per transaction. Where the challenge requires atomicity across aggregates (e.g. using a part on the order + deducting stock), the Application coordinates both in a single transaction through the `TransactionService` port (`inTransaction`, implemented with `TransactionTemplate` in `TransactionServiceImpl`; [ADR-0024](docs/adr/0024-transacao-entre-agregados-pela-application.md)): it checks every rule first and only saves inside the transaction, stock before the order, and several stock items always in id order (`InventoryReservationRules.inSavingOrder`, so two orders sharing parts never deadlock; issue #44), and the reason is stated in the code or an ADR. Any concurrency failure (optimistic lock, deadlock) is a 409, never retried automatically: whoever sent the request repeats it (issue #45, [ADR-0009](docs/adr/0009-reserva-e-baixa-de-estoque.md)). Customer e-mails go out only after the transaction. Each such flow has a test in `ServiceOrderTransactionsIntegrationTest` that breaks the command midway (failure right after saving the order, or a concurrent change of the order or of the stock) and checks nothing was saved and no e-mail went out (issues #38 and #44); a new flow across aggregates gets one too.
- **The domain model is not the persistence or API model.** `core/domain/entities` and `core/domain/valueobjects` have no persistence or JSON annotations; `dto/database` and `dto/api` (`requestmodel` / `responsemodel`) are separate and converted by `mappers`. Their classes carry the layer in the name: `*RequestModel`, `*ResponseModel` (also the schema names in Swagger) and `*DbModel` ([ADR-0023](docs/adr/0023-sufixos-dos-modelos-da-api.md)). Read models (listings, status query) may use projection queries without loading the aggregate.
- **Tests follow the model.** Each aggregate, value object and Command Object has unit tests for its creation rules, and each Application (which holds the transitions) has unit tests for its business rules (with the Services mocked), including the invalid cases, written in the business language (`shouldNotStartDiagnosisWhenOrderIsNotReceived`). Each `*ServiceImpl` has its own tests in infrastructure.

## Domain flows (from the Event Storming)

Source of truth: the final "Comandos, atores e políticas" / "Modelos de leitura e sistemas externos" timelines of the three flows on the FigJam board ([service order](https://www.figma.com/board/aNnqaoEU9iidkZAuFfqXqk/Event-Storming---P%C3%B3s-Tech?node-id=53-2307), [service order tracking](https://www.figma.com/board/aNnqaoEU9iidkZAuFfqXqk/Event-Storming---P%C3%B3s-Tech?node-id=29-2399), [parts and supplies](https://www.figma.com/board/aNnqaoEU9iidkZAuFfqXqk/Event-Storming---P%C3%B3s-Tech?node-id=53-2309)). The earlier timelines on the board (events in sequence, pivotal events, attention points) are drafts. Sticky texts are quoted in Portuguese below (as on the board) so they can be searched; the code uses the English names from the glossary.

- **Aggregates:** `Customer`, `Vehicle` (belongs to a customer), `ServiceOrder` (owns its requested services, unrequested services, parts/supplies, the `Quote` and the status history; references `RepairJob` and `InventoryItem` by id), `InventoryItem`. Plus `RepairJob`, the service catalog, which is a challenge requirement not drawn on the board.
- **Actors:** customer (*Cliente*), attendant (*Atendente*), mechanic (*Mecânico*), administrator (*Administrador*).
- **External system:** e-mail provider (*Provedor de serviço de email*), used both **outbound** (quote and "service finished" notifications) and **inbound** (the customer's reply approving or rejecting the quote).
- **Notation:** `CMD` command, `EV` domain event, `POL` policy, `ML` read model, `SE` external system. `A → B` means "A leads to B".

Pattern used across the board: an actor issues a command, the aggregate emits an event, and **every status change is a policy reacting to an event** (`EV → POL → CMD "change status" → EV "status changed to X"`). No API lets a client set a status directly. The Applications of the order enforce the transitions (ADR-0019), and the `ServiceOrder` constructor rejects inconsistent states:

```text
RECEIVED → IN_DIAGNOSIS → AWAITING_APPROVAL ─┬─ approved → IN_PROGRESS → FINISHED → DELIVERED
                                             └─ rejected ────────────────→ FINISHED → DELIVERED
```

### 1. Service order: creation and execution (*Ordem de Serviço*)

#### 1.1 Check-in and customer identification

1. Customer arrives: `CMD` "Inicia atendimento" (the actor on the board is the **customer**) → `EV` "Atendimento foi iniciado".
2. Attendant, from `ML` "Tela de listagem de clientes": `CMD` "Pesquisa cadastro do cliente no sistema" (by `documentType` + `documentNumber`), two outcomes:
   - `EV` "Cliente identificado" → go to 1.2.
   - `EV` "Cliente não identificado" → registration sub-flow:
     1. Attendant: `CMD` "Inicia cadastro do cliente" → `EV` "Cadastro foi iniciado".
     2. `POL` "Validar CPF/CNPJ do novo cliente" → `CMD` "Valida CPF/CNPJ do novo cliente" → `EV` "CPF/CNPJ validado".
     3. Attendant: `CMD` "Finaliza cadastro do cliente" → `EV` "Cliente cadastrado".
     4. Back to the customer search, which now ends in "Cliente identificado".

#### 1.2 Vehicle identification

1. Attendant, from `ML` "Tela de veículos do cliente": `CMD` "Pesquisa placa do veículo **na lista de veículos do cliente**" (the plate is searched only among that customer's vehicles), two outcomes:
   - `EV` "Veículo identificado" → go to 1.3.
   - `EV` "Veículo não identificado" → registration sub-flow:
     1. Attendant: `CMD` "Inicia cadastro do veículo" → `EV` "Cadastro foi iniciado".
     2. `POL` "Validar placa do veículo" → `CMD` "Valida placa do veículo" → `EV` "Placa validada".
     3. Attendant: `CMD` "Finaliza cadastro do veículo" → `EV` "Veículo cadastrado".
     4. Back to the plate search, which now ends in "Veículo identificado".
2. The vehicle record holds plate, brand, model and year (challenge requirement).

#### 1.3 Opening the order → `RECEIVED`

1. Only after the customer **and** the vehicle are identified. Attendant: `CMD` "Inicializa ordem de serviço" → `EV` "OS foi iniciada".
2. `POL` "Quando iniciar a OS alterar o status para Recebida" → `CMD` "Altera o status da OS para Recebida" → `EV` "Status da OS alterado para Recebida".

#### 1.4 Diagnosis → `IN_DIAGNOSIS`

1. Mechanic picks the order from `ML` "Tela de listagem de OS Recebidas" (work queue). On the board the next step is `CMD` "Inicia o diagnóstico no sistema" → `EV` "Diagnóstico iniciado no sistema"; **this command is replaced** ([ADR-0022](docs/adr/0022-diagnostico-iniciado-pelo-primeiro-item.md)): the diagnosis starts when the first item is added (step 2).
2. `POL` "Quando o primeiro item é adicionado a uma OS Recebida, o diagnóstico é iniciado e o status muda para Em diagnóstico" (ADR-0022, replaces "Quando iniciar o diagnóstico, mudar o status para Em diagnóstico") → `EV` "Status da OS alterado para Em diagnóstico". The employee who adds the first item (JWT `sub`) becomes the order's mechanic, and that moment is the diagnosis start; the role is not checked in phase 1.
3. While `RECEIVED` (the first one starts the diagnosis) or `IN_DIAGNOSIS`, the mechanic may issue, in any order and any number of times (from `AWAITING_APPROVAL` on, adding items is refused):
   - `CMD` "Adiciona serviço solicitado pelo cliente à OS" → `EV` "Serviço solicitado foi adicionado à OS" (a `RepairJob` the customer asked for).
   - `CMD` "Adiciona serviço não solicitado pelo cliente à OS" → `EV` "Serviço não solicitado adicionado à OS" (an extra service the mechanic found necessary; keep requested and unrequested distinguishable).
   - `CMD` "Adiciona peça à OS" → `EV` "Peça adicionada à OS" (this **reserves** stock, see flow 3).

#### 1.5 End of diagnosis → `AWAITING_APPROVAL` + quote

1. Mechanic: `CMD` "Finaliza o diagnóstico no sistema" → `EV` "Diagnóstico finalizado".
2. `POL` "Quando o diagnóstico é finalizado o status muda para Aguardando Aprovação e gera o orçamento" → `CMD` "Muda status para Aguardando aprovação e Gera orçamento" → `EV` "Orçamento gerado". The status change and the quote generation are one step (same transaction). The `Quote` is computed automatically from the order's services and parts.
3. `POL` "Quando orçamento da OS é gerado, enviar notificação para o email do cliente solicitando aprovação" → `CMD` "Envia notificação via email" → `SE` e-mail provider → `EV` "Notificação enviada".

#### 1.6 Customer decision (by e-mail reply)

1. Customer: `CMD` "Avalia o orçamento da OS e responde o email com a decisão" → `SE` e-mail provider (inbound) → one of:
   - `EV` "Orçamento aprovado" → 1.7.
   - `EV` "Orçamento reprovado" → 1.8.
2. The challenge requires the approval or rejection to be **recorded** on the order/quote.

#### 1.7 Approved: execution → `IN_PROGRESS` → `FINISHED`

1. Mechanic: `CMD` "Inicia serviço no sistema" → `EV` "Serviço iniciado no sistema".
2. `POL` "Quando o serviço é iniciado no sistema o status da OS é mudado para Em Execução" → `CMD` "Muda status da OS para Em execução" → `EV` "Status da OS alterado para Em Execução".
3. Mechanic: `CMD` "Finaliza o serviço no veículo" → `EV` "Serviço finalizado".
4. `POL` "Quando o serviço é finalizado no sistema, o status da OS muda para Finalizada" → `CMD` "Muda status da OS para Finalizada" → `EV` "Status da OS alterado para Finalizada".
5. The start and finish timestamps of the execution feed the "average service execution time" metric required by the challenge.
6. **Interpretation** ([ADR-0028](docs/adr/0028-fim-da-execucao-libera-reservas-nao-utilizadas.md)): finishing the execution releases every part/supply line still `RESERVED` (not used) and its stock reservation in the same transaction; from `FINISHED` on, an order has no reserved lines. Any employee may start or finish the execution in phase 1.

#### 1.8 Rejected: closing without execution → `FINISHED`

1. Attendant: `CMD` "Finaliza o atendimento e libera o veículo para entrega" → `EV` "Atendimento finalizado".
2. `POL` "Quando o atendimento é finalizado no sistema, o status da OS muda para Finalizada" → `CMD` "Muda status da OS para Finalizada" → the same `EV` "Status da OS alterado para Finalizada".

**Replaced** ([ADR-0027](docs/adr/0027-decisao-do-orcamento-e-reprovacao-finaliza-a-os.md)): there is no attendant step. Confirming the rejection releases all the order's reservations and moves it to `FINISHED` in the same transaction.

#### 1.9 Notification and delivery → `DELIVERED` (common to both branches)

1. `POL` "Quando o serviço é Finalizado, o cliente é notificado por email" → `CMD` "Envia email avisando que foi finalizado o serviço" → `SE` e-mail provider → `EV` "Cliente foi notificado via email". On the board this also runs after a rejection (status is `FINISHED` in both cases).
2. Customer: `CMD` "Busca o veículo na oficina" → `EV` "Veículo foi retirado da oficina".
3. Attendant: `CMD` "Sinaliza que veículo foi entregue no sistema" → `EV` "Veículo sinalizado como entregue".
4. `POL` "Quando o veículo é retirado da oficina status muda para Entregue" → `CMD` "Alterar status para Entregue" → `EV` "Status da OS alterado para Entregue". `DELIVERED` is final.

### 2. Service order tracking (*Acompanhamento de OS*, customer's point of view)

This flow is the customer side of steps 1.5 to 1.9:

1. `POL` "Quando orçamento da OS é gerado, enviar notificação para o email do cliente solicitando aprovação" → `CMD` "Envia notificação via email" → `SE` e-mail provider → `EV` "Orçamento recebido por email".
2. Customer: `CMD` "Avalia o orçamento da OS e responde o email com a decisão" → `SE` e-mail provider → one of:
   - `EV` "Email respondido confirmando" (→ "Orçamento aprovado" in flow 1).
   - `EV` "Email respondido recusando" (→ "Orçamento reprovado" in flow 1); on the board this goes straight to the "service finished" notification policy (step 4 here), since the order is closed without execution.
3. Status query via API. Customer: `CMD` "Consulta pelo status da OS realizada na API" → `EV` "Consultou pelo status da OS realizada na API" → `POL` "Quando uma requisição para retornar o status da OS é recebida, retorna o status atual da OS" → `CMD` "Retornar o status atual da OS" → `EV` "Status da OS obtida na API". It is a read-only query and does not change state; the board draws it after the approval, but in practice it can happen at any status.
   - **Customer identification (team decision, not on the board):** the endpoint does not use JWT. The customer must send **both** their document (`documentType` CPF/CNPJ + `documentNumber`) and the vehicle's `LicensePlate`; the pair acts as the credential.
   - Both values are validated with the same rules as registration. The query only succeeds when the vehicle with that plate belongs to the customer with that document; it returns that vehicle's service orders served for that customer (`service_order.customer_id`, so after a transfer neither owner sees the other's orders), newest first, with their current status (`POST /service-order-tracking`, issue #37).
   - Any mismatch (unknown document, unknown plate, or a plate from another customer) gets the same "not found" response, so the endpoint does not reveal which customers or plates exist.
   - The JWT requirement applies only to the administrative APIs.
4. `POL` "Quando o serviço é Finalizado, o cliente é notificado por email" → `CMD` "Envia email avisando que foi finalizado o serviço" → `SE` e-mail provider → `EV` "Cliente foi notificado via email".

So the customer receives exactly two e-mails: the quote asking for approval, and the "service finished" notice. The reply to the first is the only way the customer acts on the order.

### 3. Parts and supplies management (*Peças e Insumos*)

`InventoryItem` covers both parts (`PART`) and supplies (`SUPPLY`). Stock has two quantities to keep apart: **on hand** and **reserved** (available = on hand − reserved).

#### 3.1 Stock lifecycle (main timeline)

1. Administrator: `CMD` "Cadastrar nova peça/insumo" → `EV` "Cadastrou peça nova/insumo".
2. Administrator: `CMD` "Adicionar mais exemplares do item no estoque" → `EV` "Adicionou mais exemplares da peça/insumo no estoque" (increases on-hand quantity of an existing item).
3. Mechanic, from `ML` "Listagem de peças cadastradas": `CMD` "Adiciona peça/insumo à OS" → `EV` "Reservou peça para OS em execução". Adding to an order **only reserves**; on-hand stock is not touched. This is the same command as "Adiciona peça à OS" in step 1.4 (during diagnosis).
4. Then, for each reserved item, the mechanic either:
   - **uses it:** `CMD` "Utiliza peça/insumo na OS" → `EV` "Utilizou peça/insumo em OS" → `POL` "Quando uma peça/insumo é utilizada em uma OS, diminui-se a quantidade utilizada do item no estoque" → `CMD` "Subtrai a quantidade utilizada na OS do estoque" → `EV` "Diminuiu x unidades da peça/insumo no estoque" (deducts the quantity actually used and consumes the reservation);
   - **does not use it:** `CMD` "Não Utiliza peça/insumo na OS" → `EV` "Abdicou da reserva da peça/insumo" (the reservation is released and the quantity becomes available again; on-hand stock is unchanged).

#### 3.2 Administrative timelines

All three start from `ML` "Listagem de peças cadastradas" → Administrator: `CMD` "Identifica a peça/insumo no sistema" → `EV` "Peça foi identificada".

- **Edit:** from `ML` "Tela de detalhes do item", `CMD` "Altera os detalhes da peça/insumo" → `EV` "Editou os detalhes da peça/insumo".
- **View:** from `ML` "Tela de detalhes do item", `CMD` "Visualiza os detalhes do item" → `EV` "Visualizou os detalhes da peça/insumo".
- **Delete:** `CMD` "Exclui o cadastro do item" → `EV` "Excluiu o registro da peça/insumo".

### Read models

| Board (`ML`) | Used by | Feeds |
|---|---|---|
| Tela de listagem de clientes | Attendant | customer search by `documentType` + `documentNumber` (1.1) |
| Tela de veículos do cliente | Attendant | plate search within the customer's vehicles (1.2) |
| Tela de listagem de OS Recebidas | Mechanic | picking an order to diagnose (1.4) |
| Listagem de peças cadastradas | Mechanic, administrator | adding a part to an order (3.1), identifying an item (3.2) |
| Tela de detalhes do item | Administrator | viewing/editing an item (3.2) |

Plus the customer-facing status query, identified by document (`documentType` + `documentNumber`) + `LicensePlate` (flow 2, step 3).

### Interpretations and gaps (not explicit on the board)

Confirmed by the user (recorded in the ADRs):

- **When parts are used** ([ADR-0009](docs/adr/0009-reserva-e-baixa-de-estoque.md)): parts are reserved during diagnosis (1.4); use/not-use of each item is decided once, during execution (`IN_PROGRESS`, 1.7); using less than the reserved quantity releases the leftover and does not change the approved quote. On a rejected quote (1.8) all of the order's reservations are released, without touching on-hand stock.
- **Deleting an `InventoryItem`** ([ADR-0009](docs/adr/0009-reserva-e-baixa-de-estoque.md)): forbidden when the item has reservations or appears in any order.
- **Customer decision on the quote** ([ADR-0010](docs/adr/0010-decisao-do-orcamento-por-email.md)): a single core use case (approve/reject). In phase 1 the quote e-mail carries approve/reject links with a single-use token that open public confirmation pages (Thymeleaf, [ADR-0027](docs/adr/0027-decisao-do-orcamento-e-reprovacao-finaliza-a-os.md)); an inbound e-mail adapter may be added later for the same use case.
- **Rejected quote** ([ADR-0027](docs/adr/0027-decisao-do-orcamento-e-reprovacao-finaliza-a-os.md)): the rejection itself releases the reservations and finishes the order (`FINISHED`), replacing the attendant's "Finaliza o atendimento" step of 1.8. An approved quote leaves the order in `AWAITING_APPROVAL` until the execution starts.
- **Start of the diagnosis and mechanic assignment** ([ADR-0022](docs/adr/0022-diagnostico-iniciado-pelo-primeiro-item.md)): there is no "start diagnosis" command; adding the first item (service or part) to a `RECEIVED` order moves it to `IN_DIAGNOSIS`, and the employee who added it (JWT `sub`) becomes the mechanic. Items are accepted only while `RECEIVED` or `IN_DIAGNOSIS`.
- **Prices in the quote** ([ADR-0025](docs/adr/0025-preco-congelado-na-inclusao-do-item.md)): the quote uses the price frozen on each order line when the item was added, not the current catalog or stock price. Any employee may finish the diagnosis in phase 1; it is accepted only from `IN_DIAGNOSIS`.
- **Status `AWAITING_APPROVAL`** has no dedicated "status changed" event on the board: it is set by the same command that generates the quote ([ADR-0006](docs/adr/0006-status-da-os-por-politicas.md)).
- **Reservations left at the end of the execution** ([ADR-0028](docs/adr/0028-fim-da-execucao-libera-reservas-nao-utilizadas.md)): a part still reserved when the execution is finished was not used, so its reservation is released (on-hand stock unchanged), as on a rejected quote.

Open questions still marked on the board (diamonds): how the customer and the vehicle are identified, how CPF/CNPJ and the plate are validated, how the mechanic is assigned, how the customer sees the quote, how the customer approves/rejects it, how the customer is notified and how the reply is shaped. Ask before assuming.

### Challenge requirements outside the three flows

From [docs/ddd/Fase 1 - Tech Challenge.pdf](docs/ddd/Fase%201%20-%20Tech%20Challenge.pdf), to be covered even though the board does not draw them:

- CRUD of customers, vehicles, services (`RepairJob` catalog) and parts/supplies with stock control.
- Listing and detail of service orders.
- Average service execution time (monitoring or calculation).
- JWT authentication for the administrative APIs; validation of CPF/CNPJ and license plate.
- Proper transaction handling in the main flows (e.g. status change + quote generation; usage + stock deduction).
- Unit tests, integration tests of the main flows, and at least 80% coverage on the critical domains.
- RESTful API documented with Swagger/OpenAPI, Dockerfile, `docker-compose.yml`, and a README with the justification for the database choice.

## Architecture

Hexagonal, with a package split **by layer only** (`core` and `infrastructure`) under `com.techchallenge.autorepair`. Do not subdivide by bounded context (no `customer/`, `serviceorder/`, `inventory/` subpackages), and keep the existing folders as they are. The only exception is `core/domain/commands`, split into one subfolder per subject (the aggregate, or `employee` for the login) because it grows with every business command ([ADR-0020](docs/adr/0020-comandos-agrupados-por-assunto.md)); input rules shared by the commands of a subject may live in a package-private class there (e.g. `InventoryItemCommandRules`). Decision recorded in [ADR-0002](docs/adr/0002-arquitetura-hexagonal.md); architecture decisions are recorded as ADRs in [docs/adr](docs/adr/README.md).

```text
core/
  domain/commands/<subject>   # Command Objects (suffix Command): self-validating input of the Applications (ADR-0017), one subfolder per subject (ADR-0020): employee/, inventoryitem/, ...
  domain/entities             # entities with identity (equality by id): aggregate roots and internal entities (Employee, Customer, ServiceOrder, Quote...)
  domain/valueobjects         # immutable value objects, equal by value (Money, LicensePlate, CustomerDocument, Email, PhoneNumber, AccessToken)
  domain/base/query/pagination  # support mechanisms, not business concepts: Pagination, Page (ADR-0018)
  domain/base/events          # DomainEvent, base type of the domain events (ADR-0031)
  domain/events               # domain events (records, past tense): ServiceOrderOpened, QuoteGenerated, ServiceOrderStatusChanged...
  domain/results              # what the Applications return besides entities (records, suffix Result), read models included (ADR-0033)
  domain/rules                # pure rules shared by more than one Application (suffix Rules), without Services (ADR-0033)
  domain/enums
  domain/exceptions           # DomainException (→ 422), NotFoundException (→ 404), InvalidCredentialsException (→ 401); no Spring
  application                 # only Applications (suffix Application): use cases holding the business rules (ADR-0016, ADR-0033)
  repositories                # persistence port interfaces (one per aggregate root); implementations end in Impl
  services                    # Services (suffix Service): interfaces bridging core and infrastructure, implemented by *ServiceImpl
infrastructure/
  controllers                 # inbound REST adapters (plus the HTML quote decision pages, ADR-0027)
  dto/api/requestmodel        # API request bodies (what the client sends), suffix RequestModel (ADR-0023)
  dto/api/responsemodel       # API response bodies (what the API returns), suffix ResponseModel (ADR-0023)
  dto/database                # persistence models, suffix DbModel
  mappers                     # requestmodel -> Command, domain -> responsemodel, domain <-> database models
  plugin/clients              # external system clients (e-mail provider)
  plugin/repositories         # persistence port implementations
  plugin/security             # security Service implementations (AuthServiceImpl: BCrypt + JWT)
  plugin/events               # domain event publication (DomainEventServiceImpl) and the listeners that trigger the core policies (ADR-0031)
  plugin/services             # the other Service implementations (InventoryItemServiceImpl), when no technical subject (security, clients) fits better
  plugin/config               # all Spring configuration lives here only, in subpackages by concern (openapi/, security/, initialadmin/, core/, ...)
```

- `core` must not depend on `infrastructure`, Spring or persistence frameworks: `ArchitectureTest` (ArchUnit, test sources root package, [ADR-0029](docs/adr/0029-regras-de-arquitetura-com-archunit.md)) only lets it depend on the JDK (not `java.sql`), on itself and on `@lombok.Generated`. A new architecture rule goes there. Ports are interfaces in `core`; their implementations live in `infrastructure`.
- Business policies from the glossary (status transitions, quote generation at the end of diagnosis, part reservation/release and stock deduction on usage, customer e-mail notifications) belong in `core`, following the DDD rules above. The e-mail provider is both an outbound adapter (notifications) and an inbound one (quote approval/rejection replies).
