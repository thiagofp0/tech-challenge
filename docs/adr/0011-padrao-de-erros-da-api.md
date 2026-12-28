# ADR-0011: Padrão de erros da API com ProblemDetail (RFC 9457)

- **Status:** Aceita
- **Data:** 2026-12-08
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md), [ADR-0005](0005-idioma-do-codigo.md), [ADR-0007](0007-consulta-de-status-pelo-cliente.md), [ADR-0008](0008-jwt-nas-apis-administrativas.md), issue #10

## Contexto

A API precisa responder erros de forma previsível: regras de negócio violadas
(transição de status inválida, estoque insuficiente), recursos inexistentes, dados
de entrada inválidos, conflitos de concorrência e falhas inesperadas. Sem um padrão,
cada controller trataria os erros do seu jeito, e o Spring devolveria corpos
diferentes conforme a origem do erro (MVC, Bean Validation, Spring Security).

A [ADR-0005](0005-idioma-do-codigo.md) deixou em aberto o idioma das mensagens
exibidas ao usuário. As exceções de domínio ficam no `core`, que não pode depender
do Spring ([ADR-0002](0002-arquitetura-hexagonal.md)).

## Opções consideradas

1. **DTO de erro próprio**: formato livre, mas reinventa um padrão e não aproveita
   o tratamento que o Spring MVC já faz das próprias exceções.
2. **`ProblemDetail` (RFC 9457), nativo do Spring**: formato padronizado
   (`type`, `title`, `status`, `detail`, `instance`), com suporte pronto em
   `ResponseEntityExceptionHandler` e textos configuráveis por `MessageSource`.

Para as regras de negócio violadas, 409 Conflict e 422 Unprocessable Content foram
considerados. 422 descreve melhor "a requisição está bem formada, mas a regra de
negócio não permite"; 409 fica para conflitos de estado concorrente.

## Decisão

Adotaremos **`ProblemDetail`** (`application/problem+json`) em todas as respostas
de erro, com textos **em português**.

Mapeamento:

| Situação | Exceção | Status | `title` |
|---|---|---|---|
| Regra de negócio violada | `DomainException` (core) e subclasses | 422 | Regra de negócio violada |
| Transição inválida da OS (ação que não pode partir do status atual) | `InvalidServiceOrderTransitionException` (core, subclasse de `DomainException`) | 422 | Regra de negócio violada, com `currentStatus` e `attemptedAction` |
| Falta de estoque (reserva maior que o disponível) | `InsufficientStockException` (core, subclasse de `DomainException`) | 422 | Regra de negócio violada, com `inventoryItemId`, `requestedQuantity` e `availableQuantity` |
| Recurso não encontrado | `NotFoundException` (core) | 404 | Recurso não encontrado |
| Login com usuário ou senha inválidos (ou funcionário inativo) | `InvalidCredentialsException` (core) | 401 | Credenciais inválidas |
| Campos inválidos (Bean Validation) | `MethodArgumentNotValidException`, `HandlerMethodValidationException` | 400 | Requisição inválida |
| JSON malformado, parâmetro ausente ou de tipo errado | exceções do Spring MVC | 400 | conforme `messages.properties` |
| Método HTTP não suportado, rota inexistente | exceções do Spring MVC | 405, 404 | conforme `messages.properties` |
| Registro alterado ou disputado por outra operação (lock otimista, deadlock) | `ConcurrencyFailureException` e subclasses, como `OptimisticLockingFailureException` | 409 | Conflito de atualização |
| Violação de constraint do banco | `DataIntegrityViolationException` | 409 | Conflito com os dados existentes |
| Sem autenticação | Spring Security | 401 | Não autenticado |
| Sem permissão | Spring Security | 403 | Acesso negado |
| Qualquer outro erro | `Exception` | 500 | Erro interno |

Detalhes para quem implementa:

- As exceções de domínio ficam em `core/domain/exceptions` e não dependem do
  Spring. A mensagem delas vai para o `detail` e é exibida ao usuário, por isso é
  escrita em português. Novas regras de negócio estendem `DomainException`.
- O tratamento fica em `GlobalExceptionHandler` (`infrastructure/controllers`), que
  estende `ResponseEntityExceptionHandler`. Os textos das exceções do Spring MVC
  ficam em `src/main/resources/messages.properties`
  (`problemDetail.title.<classe>` e `problemDetail.<classe>`).
- Os erros de validação trazem a propriedade `errors`, uma lista de
  `{ "field", "message" }`. O valor enviado não é devolvido, porque pode ser
  sensível.
- O locale da aplicação é fixo em `pt_BR` (`spring.web.locale`), para que as
  mensagens do Bean Validation também saiam em português.
- `instance` recebe o caminho da requisição.
- Erros 409 de integridade e 500 não expõem a mensagem original (SQL, nomes de
  constraints, stack trace): ela só vai para o log.
- 401 e 403 saem dos filtros do Spring Security, antes dos controllers; o
  `ProblemDetailSecurityHandler` (`infrastructure/plugin/config/security`) os
  escreve no mesmo formato. O 401 leva `WWW-Authenticate: Bearer`.
- O login do funcionário (issue #15) responde 401 com `InvalidCredentialsException`,
  tratada pelo `GlobalExceptionHandler`. O `detail` é o mesmo ("Usuário ou senha
  inválidos.") para usuário inexistente, senha errada ou funcionário inativo, para
  não revelar quais logins existem. Ela não estende `DomainException`, que vira 422.
- Uma ação sobre a OS que não pode partir do status atual (issue #33) lança
  `InvalidServiceOrderTransitionException`. O `detail` segue o formato "Não é possível
  <ação>: a OS está com status "<status>". <dica>", e o corpo traz também
  `currentStatus` e `attemptedAction`, com os valores dos enums `ServiceOrderStatus` e
  `ServiceOrderAction`, para o cliente da API não depender do texto. Os status de onde
  cada ação pode partir ficam em `ServiceOrderAction`. Exemplo:

  ```json
  {
    "type": "about:blank",
    "title": "Regra de negócio violada",
    "status": 422,
    "detail": "Não é possível finalizar o diagnóstico: a OS está com status \"Recebida\". O diagnóstico ainda não foi iniciado: adicione um serviço ou uma peça antes.",
    "instance": "/service-orders/3f2a.../diagnosis/finish",
    "currentStatus": "RECEIVED",
    "attemptedAction": "FINISH_DIAGNOSIS"
  }
  ```
- Uma reserva maior que o disponível (issue #43) lança `InsufficientStockException`. O
  `detail` segue o formato
  `Estoque insuficiente de "<item>": quantidade solicitada <n>, disponível <n>.`, e o corpo traz também `inventoryItemId`, `requestedQuantity` e
  `availableQuantity`.
- A consulta de status pelo cliente ([ADR-0007](0007-consulta-de-status-pelo-cliente.md))
  usa a mesma `NotFoundException`, com a mesma mensagem para qualquer divergência.

Exemplo:

```json
{
  "type": "about:blank",
  "title": "Requisição inválida",
  "status": 400,
  "detail": "Um ou mais campos da requisição são inválidos.",
  "instance": "/api/customers",
  "errors": [
    { "field": "name", "message": "não deve estar em branco" }
  ]
}
```

## Consequências

- **Positivas:** um único formato de erro em toda a API, documentado por RFC; o
  domínio lança exceções sem conhecer HTTP; mensagens em português para o usuário.
- **Negativas / trade-offs:** o `type` fica `about:blank`, então o cliente
  distingue os erros pelo `status` e pelo `title`; as mensagens de domínio em
  português ficam no código, fora do glossário em inglês.
- **Ações decorrentes:** ~~ao configurar o JWT (issue #16), usar o
  `ProblemDetailSecurityHandler` também em `oauth2ResourceServer(...)`~~: feito em
  2026-12-17; documentar
  as respostas de erro de cada endpoint no OpenAPI.

## Referências

- [RFC 9457: Problem Details for HTTP APIs](https://www.rfc-editor.org/rfc/rfc9457).
- [Spring Framework: Error Responses](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html).
