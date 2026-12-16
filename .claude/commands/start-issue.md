---
description: Inicia o desenvolvimento de uma issue do GitHub a partir do link
argument-hint: <link da issue>
allowed-tools: Bash(gh issue view:*), Bash(git status:*), Bash(git fetch:*), Bash(git switch:*), Bash(git pull:*), Bash(git branch:*), Bash(./mvnw compile:*), Bash(./mvnw test:*), Bash(./mvnw verify:*)
---

Inicie o desenvolvimento da issue: $ARGUMENTS

Converse comigo em português. Siga as etapas na ordem e não pule as perguntas.

## 1. Ler a issue

1. Se o argumento estiver vazio ou não for um link/número de issue, peça o link e pare.
2. Leia a issue com `gh issue view <link> --json number,title,body,labels,milestone,comments,state`.
   - Se a issue estiver fechada, avise e pergunte se devo continuar.
   - Leia também os comentários: eles podem mudar o escopo.
   - Se a descrição citar outras issues (`#N`), leia-as com `gh issue view N` quando forem necessárias para entender o escopo.
3. Leia o contexto do projeto relacionado à issue: `CLAUDE.md`, `docs/ddd/linguagem-ubiqua.md`, as ADRs em `docs/adr` que tratam do assunto, `docs/modelo-de-dados.md` se houver persistência, e o código existente que será tocado.

4. Situe a issue no modelo de domínio (DDD é obrigatório, veja a seção "Domain-Driven Design" do `CLAUDE.md` e a ADR-0012): qual agregado ela toca, quais comandos, eventos e políticas do Event Storming, quais value objects e quais termos da linguagem ubíqua.

## 2. Tirar dúvidas

Se algo estiver ambíguo, faltando ou em conflito com as ADRs, com o `CLAUDE.md` ou com o Event Storming (regra de negócio, nome, contrato da API, comportamento em caso de erro, escopo, ou um conceito que não se encaixa em nenhum agregado ou termo da linguagem ubíqua), **pergunte antes de planejar**, usando a ferramenta de perguntas. Não invente regra de negócio. Se não houver dúvidas, diga isso em uma linha e siga.

## 3. Lista de tarefas

Mostre no chat:

- `#número — título` da issue e um resumo de 2 a 3 linhas do objetivo.
- **Modelo de domínio**: agregado(s) envolvido(s), comandos/eventos/políticas do Event Storming, value objects, invariantes que serão garantidas e termos novos para a linguagem ubíqua (se houver).
- Uma **lista numerada de tarefas**, pequenas e verificáveis, em ordem de execução. Para cada uma, diga o que será feito e onde (camada/pacote). Inclua, quando se aplicar:
  - domínio em `core` seguindo DDD (ADR-0019): entidades imutáveis que validam o próprio estado no construtor, value objects, eventos, enums, exceções; Command Objects com as validações do pedido; Applications com o nome do comando de negócio e as regras de transição e de contexto; ports;
  - atualização de `docs/ddd/linguagem-ubiqua.md` (e do glossário do `CLAUDE.md`) se surgir termo novo;
  - adapters em `infrastructure` (controllers, DTOs, mappers, repositórios), SQL em arquivos `.sql` na pasta `sql/` espelhando o pacote;
  - migration Flyway e atualização de `docs/modelo-de-dados.md`;
  - **testes unitários** do domínio e dos casos de uso (regras, transições de status, casos de erro);
  - **testes de integração** dos fluxos principais (controller + banco com `PostgresTestcontainersConfig`), incluindo respostas de erro `ProblemDetail`;
  - documentação OpenAPI dos endpoints;
  - ADR nova (com `docs/adr/template.md` e índice no `docs/adr/README.md`) se a issue envolver uma decisão de arquitetura;
  - atualização do `CLAUDE.md`/README se alguma convenção ou comando mudar.
- A branch que será criada: `feat/<número>-<slug-curto-em-inglês>` (ou `fix/...`, `docs/...`, `test/...`, `chore/...` conforme a natureza).

Depois pergunte, com a ferramenta de perguntas: **fazer etapa por etapa** (paro após cada tarefa, mostro o que mudou e espero o ok) **ou tudo de uma vez**. Não escreva código antes da resposta.

## 4. Preparar a branch

1. `git status`: se houver alterações não commitadas, mostre-as e pergunte o que fazer. Não descarte nada.
2. `git fetch origin`, `git switch main`, `git pull`, e crie a branch com `git switch -c <branch>`. Se a branch já existir, pergunte se devo usá-la.

## 5. Executar

Siga o modo escolhido. Em cada tarefa:

- Respeite as convenções do `CLAUDE.md`, em especial as regras de DDD (agregados, value objects, invariantes no domínio, status só por políticas), além de código em inglês, glossário, arquitetura hexagonal (`core` sem Spring nem `infrastructure`), SQL em arquivos, enums em `core/domain/enums`, erros com `DomainException`/`NotFoundException` e textos ao usuário em português.
- Escreva os testes junto com o código da tarefa, não no fim.
- Rode `./mvnw test` (ou `-Dtest=...` para a classe afetada) e só considere a tarefa concluída com os testes passando. Se o Docker não estiver rodando, avise.
- No modo etapa por etapa, ao terminar cada tarefa mostre o resumo das mudanças e os testes que passaram, e pergunte se posso seguir.

## 6. Verificação final

Antes de dizer que terminou:

1. Rode `./mvnw verify` e mostre o resultado. Não diga que passou sem ter rodado.
2. Revise o diff (`git diff main...HEAD` e `git status`) procurando: código morto, `TODO` esquecido, SQL inline, strings que deveriam ser enums, regra de negócio fora de `core`, testes faltando para casos de erro.
3. Revise a aderência ao DDD (ADR-0012 e ADR-0019): entidade que pode ficar inválida ou que muda de estado (setters públicos, campos não `final`, `@Data`/`@Setter` em modelos de domínio, métodos de operação como `addStock`/`startDiagnosis` na entidade em vez de regra na Application que cria a nova instância), regra que só depende do pedido fora do Command ou regra que depende de dado gravado dentro do Command, regra de negócio do comando fora da `*Application` (no controller, no `*ServiceImpl` ou no repositório), Application chamando repositório ou tecnologia direto, classes sem os sufixos `Application`/`Service`/`ServiceImpl`/`Impl`/`Command`, Application recebendo valores soltos ou RequestModel em vez de um Command Object (ADR-0017), conversão RequestModel → Command fora do controller), acesso a entidades internas sem passar pela raiz, referência a outro agregado por objeto em vez de id, tipos primitivos onde caberia value object, status alterado fora de uma política, anotações de persistência/JSON em `core/domain/entities` ou `core/domain/valueobjects`, entidade fora de `domain/entities` ou value object fora de `domain/valueobjects`, nomes fora da linguagem ubíqua, termo novo não registrado em `linguagem-ubiqua.md`.
4. Se o projeto tiver JaCoCo, confira a cobertura (meta: 80% nos domínios críticos). Se tiver ArchUnit, confirme que as regras passam.
5. Confira item a item se tudo o que a issue pede foi feito. Liste o que ficou de fora, se algo ficou, e por quê.

Termine com um resumo do que foi feito e sugira rodar `/open-pr` para commitar e abrir o PR. **Não faça commit nem push neste comando.**
