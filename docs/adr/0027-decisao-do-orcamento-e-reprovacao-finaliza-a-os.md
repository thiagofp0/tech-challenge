# ADR-0027: Decisão do orçamento em páginas públicas, com a reprovação finalizando a OS

- **Status:** Aceita
- **Data:** 2026-12-20
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0006](0006-status-da-os-por-politicas.md), [ADR-0009](0009-reserva-e-baixa-de-estoque.md), [ADR-0010](0010-decisao-do-orcamento-por-email.md), [ADR-0024](0024-transacao-entre-agregados-pela-application.md), [ADR-0026](0026-envio-do-orcamento-por-email.md), issue #31

## Contexto

O e-mail do orçamento traz links de decisão com um token de uso único (ADR-0026). Abrir
o link só pode mostrar o resumo e pedir a confirmação, porque leitores de e-mail abrem os
links sozinhos; a decisão é registrada só quando o cliente confirma. O cliente não tem
login, e o link é aberto no navegador, onde uma resposta JSON não serve.

No board (fluxo 1.8), depois da reprovação o **atendente** dá o comando "Finaliza o
atendimento e libera o veículo para entrega", e só então a OS vai para "Finalizada". A
issue #31 pede que a reprovação libere as reservas e leve a OS direto para `FINISHED`.

## Opções consideradas

1. **Reprovação só registra a decisão; o atendente finaliza depois**: fiel ao board, mas
   exige mais um comando e deixa a OS parada em `AWAITING_APPROVAL` com o orçamento
   reprovado até alguém lembrar de finalizá-la.
2. **Reprovação finaliza a OS no mesmo passo**: nada será executado, então não há o que o
   atendente fazer antes da entrega; as reservas são liberadas na hora.

Para as páginas:

1. **Thymeleaf, renderizado pela aplicação**: páginas simples, sem JavaScript, com o
   escape de HTML do template.
2. **HTML estático com JavaScript chamando uma API JSON**: sem dependência nova, mas com
   duas rotas e código no navegador.
3. **Só API JSON**: o cliente veria JSON cru ao clicar no link.

## Decisão

Adotaremos a reprovação finalizando a OS no mesmo passo, e páginas Thymeleaf públicas
para a decisão.

- Um único caso de uso, `ServiceOrderApplication.decideQuote(DecideQuoteCommand)`
  (ADR-0010), com o token e a decisão (`APPROVED` ou `REJECTED`). O orçamento precisa
  estar `PENDING`; um link já usado responde que o orçamento já foi aprovado ou reprovado.
  - **Aprovado:** o orçamento fica `APPROVED` com a data da decisão, e a OS continua em
    `AWAITING_APPROVAL` até o mecânico iniciar a execução (fluxo 1.7). As reservas ficam.
  - **Reprovado:** o orçamento fica `REJECTED`, cada peça/insumo da OS vira `RELEASED`, a
    quantidade reservada de cada item do estoque diminui (a em mãos não muda, ADR-0009), e
    a OS vai para `FINISHED` com a data da finalização. A OS e os itens do estoque são
    gravados na mesma transação (ADR-0024); o lock otimista recusa uma decisão
    concorrente.
- `ServiceOrderApplication.reviewQuote(ReviewQuoteCommand)` só lê: devolve a OS, o
  cliente e o veículo para a página.
- O token é procurado pelo hash (`ServiceOrderService.findServiceOrderIdByQuoteDecisionToken`).
  O hash continua gravado depois da decisão, para o link usado mostrar o que foi decidido.
  Um token desconhecido dá 404 "Link de decisão inválido."; um fora do formato gerado é
  recusado pelo comando, com a mesma mensagem.
- `QuoteDecisionController` (`@Controller`, fora do Swagger):
  - `GET /quote-decisions/{token}?decision=APPROVED|REJECTED` mostra o resumo e o botão
    da decisão do link (os dois, se o link não trouxer uma válida);
  - `POST /quote-decisions/{token}` (formulário com `decision`) registra a decisão e
    redireciona (303) ao `GET`, que mostra o orçamento decidido. Recarregar a página não
    reenvia a decisão.
- Os erros dessas páginas viram uma página HTML com o mesmo status da API (404, 409, 422,
  500), no `QuoteDecisionExceptionHandler`, no lugar do ProblemDetail em JSON (ADR-0011).
- `QuoteDecisionSecurityConfig`: cadeia de filtros própria, sem JWT, só para
  `/quote-decisions/{token}`. `Referrer-Policy: no-referrer` e `Cache-Control: no-store`
  para o token da URL não vazar, e uma Content-Security-Policy restrita. Sem CSRF: o
  formulário só funciona com o token secreto, que um site de terceiros não conhece.

## Consequências

- **Positivas:** o cliente decide em dois cliques, sem login; a OS reprovada não fica
  esquecida e o estoque reservado volta a ficar disponível na hora; o mesmo caso de uso
  serve a um futuro adaptador de e-mail de entrada (ADR-0010).
- **Negativas / trade-offs:** diverge do board, onde o atendente finaliza depois da
  reprovação; uma dependência nova (Thymeleaf) e páginas fora da API JSON documentada no
  Swagger; o token fica válido para consulta depois da decisão (só para ver, nunca para
  decidir de novo).
- **Ações decorrentes:** o e-mail de "OS finalizada", que vale também para a reprovação,
  fica na issue #101; a OS aprovada segue para a execução nas issues da máquina de
  estados (#32, #34).

## Referências

- [Event Storming](../ddd/Event%20Storming%20-%20Pós-Tech.pdf), fluxos 1.6, 1.8 e 2.
- [Linguagem ubíqua](../ddd/linguagem-ubiqua.md): Decisão do Orçamento, Reprovação do Orçamento.
