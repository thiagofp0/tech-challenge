---
description: Commita o que foi feito e abre um PR para a main que fecha a issue
argument-hint: [número ou link da issue]
allowed-tools: Bash(git status:*), Bash(git diff:*), Bash(git log:*), Bash(git branch:*), Bash(git add:*), Bash(git commit:*), Bash(git push:*), Bash(git fetch:*), Bash(gh issue view:*), Bash(gh pr view:*), Bash(gh pr list:*), Bash(gh pr create:*), Bash(./mvnw verify:*)
---

Commite o trabalho atual e abra um PR para a `main`. Argumento (opcional): $ARGUMENTS

Converse comigo em português. O título e a descrição do PR também são em português; a mensagem de commit segue o padrão do histórico (em inglês).

## 1. Descobrir a issue

O número da issue vem, nesta ordem:

1. do argumento (número ou link);
2. do nome da branch atual (`feat/<número>-...`);
3. se nenhum dos dois der um número, pergunte e pare até eu responder.

Confirme que a issue existe com `gh issue view <número> --json number,title,state`.

## 2. Conferir o estado

1. Se a branch atual for `main`, pare e avise: o trabalho precisa estar numa branch própria.
2. `git status` e `git diff` (incluindo arquivos não rastreados). Se não houver nada para commitar e a branch não tiver commits à frente da `main`, avise e pare.
3. **Não inclua** arquivos com segredos ou locais (`.env`, credenciais, `.claude/settings.local.json`, saídas de build). Se aparecer algum, avise e deixe-o de fora.
4. Rode `./mvnw verify`. Se falhar, mostre o erro e pare: não commite nem abra PR com build quebrado.
5. Passe o diff pelas regras de DDD do `CLAUDE.md` (seção "Domain-Driven Design", ADR-0012). Se algo violar essas regras (modelo anêmico, regra fora do agregado, status alterado fora de política, termo fora da linguagem ubíqua), aponte e pergunte se devo corrigir antes de seguir.

## 3. Commit

- Adicione os arquivos pelo nome (não use `git add -A`/`git add .`).
- Mensagem no padrão do repositório (veja `git log`): Conventional Commits em inglês, `<tipo>: <resumo>` (`feat`, `fix`, `docs`, `test`, `refactor`, `chore`), e no corpo uma lista com `- ` das mudanças principais.
- Se a branch já tiver commits e só faltar o push, não crie um commit vazio.

## 4. Push e PR

1. `git push -u origin <branch>`.
2. Veja se já existe PR para a branch (`gh pr list --head <branch>`). Se existir, mostre o link e não crie outro.
3. Crie o PR com `gh pr create --base main --head <branch> --title "<título>" --body-file <arquivo>` (escreva o corpo num arquivo temporário no scratchpad para preservar as quebras de linha):
   - **Título:** no mesmo formato do commit principal (`feat: ...`).
   - **Descrição**, em português:

     ```markdown
     ## Resumo
     <2 a 4 linhas: o que a issue pedia e o que foi entregue>

     ## O que foi feito
     - <mudança 1>
     - <mudança 2>

     ## Testes
     - <testes unitários e de integração adicionados/alterados>
     - `./mvnw verify` passando

     ## Observações
     <decisões, ADRs novas, pendências; omita a seção se não houver>

     Closes #<número>
     ```

   - A **última linha** da descrição deve ser exatamente `Closes #<número>`, sem nada depois (nem linha de assinatura), para a issue fechar no merge.
4. **Não faça merge do PR.**

Termine mostrando o link do PR e o hash do commit.
