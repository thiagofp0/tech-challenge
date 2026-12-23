# ADR-0029: Regras de arquitetura verificadas com ArchUnit

- **Status:** Aceita
- **Data:** 2026-12-22
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md), [ADR-0003](0003-spring-data-jdbc.md), [ADR-0006](0006-status-da-os-por-politicas.md), [ADR-0013](0013-cobertura-de-testes-com-jacoco.md), [ADR-0014](0014-pipeline-de-ci.md), issue #34

## Contexto

Algumas regras do projeto são de estrutura, não de comportamento, e nenhum teste
unitário ou de integração quebra quando elas são violadas:

- a [ADR-0002](0002-arquitetura-hexagonal.md) proíbe o `core` de depender da
  `infrastructure`, do Spring ou de frameworks de persistência. O `CLAUDE.md` já
  pedia um teste com ArchUnit, que não existia;
- a [ADR-0006](0006-status-da-os-por-politicas.md) diz que nenhuma API define o status
  da OS. Com a issue #34, o status novo vem sempre do `ServiceOrderAction`. Basta,
  porém, um campo `status` num `*RequestModel` ou num Command Object para abrir esse
  caminho sem que nenhum teste perceba.

Revisão de código pega esses casos só às vezes.

## Opções consideradas

1. **Só revisão de código**: não custa nada, mas depende da atenção de quem revisa.
2. **Teste JUnit com reflexão**: sem dependência nova, mas cada regra (pacotes,
   dependências entre classes) precisa ser escrita à mão e fica difícil de ler.
3. **ArchUnit** (`archunit-junit5`, escopo de teste): regras declarativas sobre o
   bytecode, com mensagens claras de violação. Contra: uma dependência de teste a mais.

## Decisão

Adotaremos o **ArchUnit**, com a versão fixada na propriedade `archunit.version` do
`pom.xml`. As regras ficam em `ArchitectureTest`, no pacote raiz dos testes
(`com.techchallenge.autorepair`), e analisam só as classes de produção:

- **o `core` só depende do JDK e de si mesmo.** A única exceção é o
  `@lombok.Generated`, que chega ao bytecode para o JaCoCo ignorar o código gerado. As
  outras anotações do Lombok usadas no domínio são de código-fonte;
- **o `core` não usa `java.sql`**: JDBC é do JDK, mas é persistência
  ([ADR-0003](0003-spring-data-jdbc.md));
- **nenhum `*RequestModel` e nenhum Command Object usa `ServiceOrderStatus`**: o
  status resulta da ação ([ADR-0006](0006-status-da-os-por-politicas.md)).

As regras rodam no `./mvnw test`, portanto também no CI
([ADR-0014](0014-pipeline-de-ci.md)). Toda regra nova de arquitetura vai para o
mesmo teste.

## Consequências

- **Positivas:** a arquitetura hexagonal e a regra "status só por política" quebram o
  build quando violadas; as regras ficam documentadas em código.
- **Negativas / trade-offs:** uma dependência de teste a mais. Uma listagem que
  precise filtrar por status (ex.: a fila de "OS Recebidas", issue #36) deve receber o
  filtro como parâmetro de consulta, fora dos `*RequestModel` e dos Command Objects. Se
  isso não servir, a regra precisa ser revista numa ADR.
  **Atualização (issue #36):** a listagem de OS recebe o filtro como parâmetro de
  consulta (`?status=`, já tipado como `ServiceOrderStatus` no controller, então um
  status desconhecido dá 400). O `SearchServiceOrdersCommand` carrega os **nomes** dos
  status (`Set<String>`) e a `ServiceOrderApplication` os converte com
  `ServiceOrderStatus.fromName`. Assim a regra continua valendo sem exceções: nenhum
  Command Object carrega o enum, e um comando de consulta não tem como mudar o status.
- **Ações decorrentes:** registrar no `CLAUDE.md` onde ficam as regras.

## Referências

- [ArchUnit User Guide](https://www.archunit.org/userguide/html/000_Index.html)
- [CLAUDE.md](../../CLAUDE.md), seção "Architecture".
