# ADR-0013: Cobertura de testes com JaCoCo e mínimo de 80% no core

- **Status:** Aceita
- **Data:** 2026-12-08
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md), [ADR-0012](0012-domain-driven-design.md), issues #11, #51 e #52

## Contexto

O desafio exige testes unitários, testes de integração dos fluxos principais e
**ao menos 80% de cobertura nos domínios críticos**, sem definir quais são eles.
As [ADR-0002](0002-arquitetura-hexagonal.md) e [ADR-0012](0012-domain-driven-design.md)
concentram as regras de negócio no `core` (agregados, value objects, políticas,
serviços de domínio e casos de uso), isolado do Spring e do banco. O
`infrastructure` contém configuração, adapters e mapeamentos, cobertos sobretudo
pelos testes de integração.

A meta precisa ser verificada automaticamente no build, e não só medida de vez
em quando, e o relatório deve servir de evidência na entrega.

## Opções consideradas

1. **Regra sobre todo o `core`** (`domain`, `application`, `services`): cobre
   onde estão as invariantes e a orquestração dos fluxos, tudo testável sem
   infraestrutura. Contra: exige testes unitários também dos casos de uso.
2. **Regra só sobre `core.domain` e `core.services`**: mais fácil de atingir, mas
   deixa os casos de uso (onde ficam as transações dos fluxos principais) fora da meta.
3. **Regra sobre o projeto inteiro**: mais rígido, mas força testar configuração
   e código gerado pelo framework, sem ganho proporcional.

Quanto às métricas, considerou-se só linhas, só instruções (padrão do JaCoCo) e
linhas + branches.

## Decisão

Adotaremos o **JaCoCo** (`jacoco-maven-plugin`, versão fixada na propriedade
`jacoco.version` do `pom.xml`), com os **domínios críticos definidos como todo o
pacote `com.techchallenge.autorepair.core`**.

- `prepare-agent` instrumenta os testes do Surefire, com `append=false`, para
  que cada build meça só os próprios testes, mesmo sem `clean`.
- Na fase `verify`, `report` gera o relatório de todo o projeto em
  `target/site/jacoco/` (`index.html`, `jacoco.xml`, `jacoco.csv`).
- Na mesma fase, `check` falha o build se o bundle filtrado por
  `com/techchallenge/autorepair/core/**` tiver menos de **80% de linhas** ou
  **80% de branches** cobertas. Branches entram para pegar os caminhos de erro
  das invariantes (transições inválidas, estoque insuficiente).

## Consequências

- **Positivas:** a meta do desafio vira regra do build (`./mvnw verify`); uma
  regra de negócio sem teste quebra o build; o relatório serve de evidência
  (issue #52).
- **Negativas / trade-offs:** cada caso de uso novo precisa de teste unitário
  (com ports simulados), não só de teste de integração. Enquanto o `core` não
  tiver nenhum `if`, a regra de branches não tem o que medir e não falha.
- **Ações decorrentes:** rodar `./mvnw verify` antes de abrir PR (o CI também
  o roda em todo PR, ver [ADR-0014](0014-pipeline-de-ci.md)); anexar o
  relatório como evidência de cobertura (issues #51 e #52).

## Referências

- [Fase 1 - Tech Challenge.pdf](../ddd/Fase%201%20-%20Tech%20Challenge.pdf)
- [JaCoCo Maven plug-in](https://www.jacoco.org/jacoco/trunk/doc/maven.html)
