# ADR-0023: Sufixos RequestModel e ResponseModel nos modelos da API

- **Status:** Aceita
- **Data:** 2026-12-20
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md) (camadas), [ADR-0017](0017-command-objects.md) (Command Objects), [ADR-0018](0018-paginacao-das-listagens.md) (cita o antigo `PageResponse`)

## Contexto

Os modelos da API ficam em `infrastructure/dto/api/requestmodel` e
`infrastructure/dto/api/responsemodel`. O `CLAUDE.md` e as ADRs os chamam de
"RequestModel" e "ResponseModel". As classes, porém, terminavam só em `Request` e
`Response` (`CustomerDetailsRequest`, `CustomerResponse`), enquanto os modelos de
persistência, em `dto/database`, já terminavam em `DbModel`.

Dois problemas apareceram:

- Num controller convivem o modelo da requisição e o Command do core
  (`AddRepairJobRequest` e `AddRequestedRepairJobCommand`). "Request" é uma palavra
  genérica, que também aparece em tipos do Spring (`WebRequest`, `HttpServletRequest`).
  O nome não deixava claro que a classe é um modelo de fronteira da API.
- A convenção de nomes era diferente entre as duas famílias de modelos de fronteira
  (`DbModel` de um lado, `Request`/`Response` do outro).

## Opções consideradas

1. **Manter `Request`/`Response`**: é o padrão mais comum em projetos Spring e dá nomes
   curtos, mas mantém a assimetria com `DbModel` e com o nome dos pacotes.
2. **Sufixos `RequestModel`/`ResponseModel`, com o Swagger mantendo os nomes antigos**
   (`@Schema(name = ...)`): preserva o contrato publicado. Por outro lado, o nome no
   código e o nome no Swagger ficam diferentes, e o `PageResponseModel<T>` genérico não
   aceita um nome fixo sem juntar todas as páginas num único schema.
3. **Sufixos `RequestModel`/`ResponseModel` também no Swagger**: um só nome por classe,
   no código e na documentação.

## Decisão

Adotaremos a opção 3. Toda classe de `dto/api/requestmodel` termina em
`RequestModel`, e toda classe de `dto/api/responsemodel` termina em `ResponseModel`,
inclusive as de apoio (`MoneyResponseModel`, `PageResponseModel`,
`FieldErrorResponseModel`). Os schemas do Swagger usam esses mesmos nomes (por exemplo,
`CustomerResponseModel` e `PageResponseModelCustomerResponseModel`). Os modelos de
persistência continuam com `DbModel`.

O sufixo diz de que camada a classe é, não se ela valida algo. Os RequestModels
continuam com o Bean Validation (formato do pedido, que gera 400), e as regras do pedido
dentro do core continuam no Command (que gera 422).

## Consequências

- **Positivas:** cada família de modelo de fronteira tem um sufixo de camada
  (`RequestModel`, `ResponseModel`, `DbModel`). Os nomes não se confundem com Commands
  nem com tipos do Spring.
- **Negativas / trade-offs:** os nomes ficam mais longos
  (`ServiceOrderRepairJobResponseModel`). Os nomes dos schemas no Swagger mudam, o que
  afeta um cliente gerado a partir do OpenAPI antigo. O JSON trafegado não muda.
- **Ações decorrentes:** as 20 classes foram renomeadas, e a regra está no `CLAUDE.md`.
  A ADR-0018 continua citando o nome antigo `PageResponse`, que hoje é
  `PageResponseModel`.

## Referências

- [CLAUDE.md](../../CLAUDE.md): seções "Domain-Driven Design" e "Architecture".
