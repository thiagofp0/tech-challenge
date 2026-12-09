# ADR-0014: Pipeline de CI com GitHub Actions como check obrigatório da main

- **Status:** Aceita
- **Data:** 2026-12-08
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0013](0013-cobertura-de-testes-com-jacoco.md), issue #12

## Contexto

A [ADR-0013](0013-cobertura-de-testes-com-jacoco.md) transformou a meta de 80%
de cobertura no `core` em regra do build (`./mvnw verify`), mas depende de cada
pessoa rodar o `verify` antes de abrir o PR. Os testes de integração precisam
de Docker (Testcontainers com `postgres:18-alpine`), o que torna fácil pular
essa etapa localmente. O repositório está no GitHub, e a `main` não tinha
nenhuma proteção: qualquer PR podia ser mergeado com o build quebrado.

## Opções consideradas

1. **GitHub Actions** rodando `./mvnw verify`: nativo do repositório, gratuito
   para repositório público, runners Linux já trazem Docker (Testcontainers
   funciona sem configuração) e o resultado vira um check do PR que a proteção
   de branch pode exigir.
2. **Serviço externo** (Jenkins, CircleCI etc.): mais uma conta e integração
   para manter, sem ganho para o tamanho do projeto.
3. **Só disciplina local / hook de pre-push**: não é verificável por quem
   revisa o PR e pode ser contornado.

## Decisão

Adotaremos um workflow do **GitHub Actions** em `.github/workflows/ci.yml`, com
o job `build` como **check obrigatório** na proteção da `main`.

- **Gatilhos:** `pull_request` para a `main`, `push` na `main` e execução
  manual (`workflow_dispatch`). Um push novo na mesma branch cancela a
  execução anterior.
- **Etapas:** Temurin 25 com cache do Maven e `./mvnw -B -ntp verify`, ou seja,
  compilação, testes unitários e de integração (Testcontainers usa o Docker do
  runner) e o `check` do JaCoCo da ADR-0013. O build falha se qualquer teste
  falhar ou se a cobertura do `core` ficar abaixo de 80%.
- **Evidências:** o resumo do job mostra a cobertura de linhas e branches do
  `core`. O relatório do JaCoCo (`target/site/jacoco`) é publicado como
  artefato `jacoco-report`. Se o build falhar, os relatórios do Surefire também
  são publicados, como artefato `surefire-reports`.
- **Segredos:** nenhum. Os testes não leem o `.env` e o workflow tem só
  permissão de leitura (`contents: read`).
- **Proteção da `main`:** exige o check `build` e que a branch do PR esteja
  atualizada com a `main` (strict). Não exige review e não se aplica aos
  administradores.

## Consequências

- **Positivas:** nenhum PR entra na `main` com build, teste ou cobertura
  quebrados; o relatório de cobertura fica disponível em cada execução como
  evidência (issues #51 e #52); nada precisa de configuração além do repositório.
- **Negativas / trade-offs:** cada PR espera alguns minutos de CI (download da
  imagem do PostgreSQL incluído); com a regra de branch atualizada, um PR
  precisa ser atualizado (e rodar o CI de novo) sempre que a `main` avançar.
- **Ações decorrentes:** se o job for renomeado, atualizar o check obrigatório
  na proteção da `main`, senão nenhum PR poderá ser mergeado. O `mvnw` deve
  continuar versionado como executável (`100755`).

## Referências

- [ADR-0013](0013-cobertura-de-testes-com-jacoco.md)
- [GitHub Actions: workflow syntax](https://docs.github.com/actions/writing-workflows/workflow-syntax-for-github-actions)
- [Branches protegidas](https://docs.github.com/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches)
