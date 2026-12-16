# ADR-0017: Command Objects como entrada das Applications

- **Status:** Aceita (local dos comandos revisto pela [ADR-0020](0020-comandos-agrupados-por-assunto.md))
- **Data:** 2026-12-15
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md), [ADR-0011](0011-padrao-de-erros-da-api.md), [ADR-0016](0016-applications-e-services-no-core.md), issue #15 (login e emissão do JWT)

## Contexto

As Applications ([ADR-0016](0016-applications-e-services-no-core.md)) conferem as
regras de negócio de um comando. Elas não podem receber os modelos da API
(`dto/api/requestmodel`), porque uma camada interna (o `core`) não pode depender de
uma externa (`infrastructure`, [ADR-0002](0002-arquitetura-hexagonal.md)). Receber os
valores soltos (`authenticate(String username, String password)`) obriga cada
Application a conferir a entrada antes de chegar às regras, e assinaturas com muitos
parâmetros do mesmo tipo ficam fáceis de trocar por engano.

## Opções consideradas

1. **Valores soltos na assinatura da Application**: simples, mas mistura a
   validação da entrada com as regras de negócio.
2. **Application recebe o RequestModel**: viola a regra de dependência entre as
   camadas.
3. **Command Object do core, montado pelo controller**: a entrada chega à Application
   como um objeto do core, que já se validou na construção.

## Decisão

Adotaremos **Command Objects** como entrada das Applications.

- O Command Object fica em `core/domain/commands`, com o nome do comando de negócio e
  o sufixo `Command` (ex.: `AuthenticateEmployeeCommand`). É um `record` imutável.
  *Revisto pela [ADR-0020](0020-comandos-agrupados-por-assunto.md): os comandos ficam
  em subpastas por assunto, como `core/domain/commands/employee`.*
- Ele funciona como uma entidade, só que para a requisição: **tem as próprias regras
  de construção** (campos obrigatórios, tamanhos, formatos) e lança `DomainException`
  quando não são atendidas. Value objects entram nele já validados (ex.: um
  `CustomerDocument` num comando de cadastro de cliente).
- O **controller** recebe o RequestModel e, **antes de chamar a Application**,
  converte-o no Command Object chamando o mapper do assunto
  (`infrastructure/mappers`, ex.: `AuthMapper.toCommand(request)`). A conversão fica no
  controller porque ele está na borda da arquitetura e conhece os dois lados; o `core`
  nunca chama uma classe da infraestrutura.
- A **Application recebe o comando já válido** e cuida só das regras de negócio mais
  complexas, sem conferir de novo a entrada (nulo, vazio, formato).
- O RequestModel **mantém o Bean Validation** (`@NotBlank` etc.): campos ausentes ou
  malformados respondem 400 com a lista `errors`
  ([ADR-0011](0011-padrao-de-erros-da-api.md)). O Command garante as mesmas regras
  dentro do core, para continuar válido mesmo quando for criado por outro adaptador
  de entrada (como um futuro adaptador de e-mail); nesse caminho, a violação responde
  422.

## Consequências

- **Positivas:** a Application recebe uma entrada válida e tipada e fica só com as
  regras de negócio; o `core` não conhece a API; o mesmo comando serve a qualquer
  adaptador de entrada.
- **Negativas / trade-offs:** uma classe e um mapeamento a mais por comando; parte das
  validações de entrada fica repetida no RequestModel e no Command.
- **Ações decorrentes:** toda Application nova recebe um Command Object; os testes
  de cada Command cobrem as regras de construção, inclusive os casos inválidos.

## Referências

- Issue #15: `AuthenticateEmployeeCommand`, `AuthMapper.toCommand` e `AuthController`.
