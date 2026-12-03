# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Tech Challenge (Phase 1) backend for an auto repair shop: customers, vehicles, service orders, quotes and parts inventory. Java 25, Spring Boot 4.2, Spring Data JDBC (not JPA), Flyway, Spring Security OAuth2 client, springdoc OpenAPI, Lombok. The project is at skeleton stage: only `AutorepairApplication` exists under `com.techchallenge.autorepair`.

The domain is defined in [linguagem-ubiqua.md](linguagem-ubiqua.md) (ubiquitous language, business policies, read models) and in the Event Storming board ([FigJam](https://www.figma.com/board/aNnqaoEU9iidkZAuFfqXqk/Event-Storming---P%C3%B3s-Tech), also exported as a PDF at the repo root). Read the glossary and the "Domain flows" section below before modeling anything.

## Commands

On Windows use `mvnw.cmd` (or `./mvnw` from Git Bash).

```bash
./mvnw compile                                   # build
./mvnw test                                      # all tests
./mvnw test -Dtest=AutorepairApplicationTests     # single test class
./mvnw test -Dtest=SomeTest#someMethod            # single test method
./mvnw spring-boot:run                           # run the app
```

`spring-boot-docker-compose` starts the services in `compose.yaml` automatically on `spring-boot:run`. The file is still empty (`services: {}`); PostgreSQL is the intended database. Flyway migrations go in `src/main/resources/db/migration`.

## Conventions

- **All code is in English**: packages, classes, methods, variables, DB tables/columns, migration names, enum values. Conversation and documentation (`linguagem-ubiqua.md`, etc.) stay in Portuguese.
- Adopted glossary (PT → EN):

  | Portuguese | English |
  |---|---|
  | Cliente | `Customer` |
  | Veículo | `Vehicle` |
  | Ordem de Serviço (OS) | `ServiceOrder` |
  | Orçamento | `Quote` |
  | Peça/Insumo | `InventoryItem` (type `PART` / `SUPPLY`) |
  | Serviço do catálogo | `RepairService` |
  | CPF/CNPJ | `TaxId` |
  | Placa | `LicensePlate` |
  | Dinheiro | `Money` |

  Service order status: `RECEIVED → IN_DIAGNOSIS → AWAITING_APPROVAL → IN_PROGRESS → FINISHED → DELIVERED`, plus the rejection branch `AWAITING_APPROVAL → FINISHED` (see below).

## Domain flows (from the Event Storming)

Aggregates: `Customer`, `Vehicle`, `ServiceOrder` (owns its requested/unrequested services, parts and the `Quote`), `InventoryItem`. Actors: customer, attendant, mechanic, administrator. External system: e-mail provider (outbound notifications **and** inbound customer replies).

### 1. Service order creation and execution
1. **Check-in (attendant):** start the attendance, look the customer up by `TaxId`. If not found, start registration → validate CPF/CNPJ → finish registration. Then look the plate up **in that customer's vehicle list**; if not found, start registration → validate `LicensePlate` → finish registration. A service order can only be opened once both customer and vehicle are identified.
2. Opening the order sets it to `RECEIVED` automatically.
3. **Diagnosis (mechanic):** the mechanic picks an order from the list of `RECEIVED` orders and starts diagnosis → `IN_DIAGNOSIS`. Only during diagnosis the mechanic adds requested services, unrequested services and parts to the order.
4. Finishing diagnosis → `AWAITING_APPROVAL` **and** the quote is generated from the order's services and parts → policy sends the quote by e-mail asking for approval.
5. **Decision (customer, by replying to the e-mail):**
   - Approved → mechanic starts the service → `IN_PROGRESS` → mechanic finishes the service → `FINISHED`.
   - Rejected → attendant closes the attendance and releases the vehicle → `FINISHED` (no execution).
6. On `FINISHED` the customer is notified by e-mail. When the customer picks the vehicle up, the attendant marks it delivered → `DELIVERED`.

Status changes are never set directly by a client: each is a policy reacting to a domain event (order opened, diagnosis started/finished, service started/finished, vehicle picked up, quote rejected). Enforce valid transitions in the `ServiceOrder` aggregate.

### 2. Service order tracking (customer)
- Customer receives the quote e-mail and replies confirming or rejecting; the reply arrives through the e-mail provider and drives the decision above.
- Customer queries the order status through the API; the policy simply returns the current status (requires customer authentication).
- Customer is notified by e-mail when the quote is generated and when the service is finished.

### 3. Parts and supplies management
- **Administrator:** registers an `InventoryItem`, adds stock to an existing item, and views/edits/deletes items (selected from the item list).
- **Mechanic:** adding a part to an order **reserves** it (does not deduct stock). Using it in the order deducts the used quantity from stock (policy). Not using it releases the reservation back to availability.

### Read models
Customer list, customer's vehicles, list of `RECEIVED` service orders (mechanic's work queue), inventory item list (with stock), item details.

### Open questions on the board
How the mechanic is assigned, exactly how customer/vehicle/CPF-CNPJ/plate are identified and validated, how the customer views the quote and how the e-mail reply is parsed. Ask before assuming.

## Architecture

Hexagonal, with a **purely technical** package split under `com.techchallenge.autorepair`. Do not subdivide by bounded context (e.g. no `customer/`, `serviceorder/`, `inventory/` subpackages): this was tried and explicitly reverted.

```
core/
  domain/models, domain/enums, domain/services
  application/usecases, application/ports     # port interfaces (repositories, notification)
infrastructure/
  controllers, persistence/repository, mappers, adapters
  config                                      # all Spring configuration lives here only
```

- `core` must not depend on `infrastructure`, Spring or persistence frameworks. Ports are interfaces in `core/application/ports`; their implementations live in `infrastructure`.
- Business policies from the glossary (status transitions, quote generation at the end of diagnosis, part reservation/release and stock deduction on usage, customer e-mail notifications) belong in `core`. The e-mail provider is both an outbound adapter (notifications) and an inbound one (quote approval/rejection replies).
