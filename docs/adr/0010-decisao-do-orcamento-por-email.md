# ADR-0010: Decisão do cliente sobre o orçamento por e-mail, com endpoint alternativo

- **Status:** Aceita
- **Data:** 2026-12-03
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md), [ADR-0006](0006-status-da-os-por-politicas.md), [ADR-0008](0008-jwt-nas-apis-administrativas.md)

## Contexto

No Event Storming, ao fim do diagnóstico o orçamento é enviado ao e-mail do cliente,
que **responde o e-mail** aprovando ou reprovando. O board deixa em aberto como essa
resposta é recebida e interpretada ("Como será a resposta?"). O desafio aceita
"enviar **ou disponibilizar**" o orçamento e exige que a aprovação ou reprovação
fique registrada na OS.

Ler respostas de e-mail exige uma caixa de entrada monitorada (IMAP ou webhook de um
provedor), associar a resposta à OS certa e interpretar texto livre, o que aumenta o
risco e o esforço da fase 1.

## Opções consideradas

1. **Ler a resposta do e-mail (IMAP ou webhook de entrada do provedor)**: fiel ao
   board, mas exige infraestrutura de e-mail de entrada, associação da resposta à
   OS e interpretação de texto livre.
2. **Endpoint REST de decisão, com links no e-mail**: o e-mail do orçamento traz
   links "aprovar" e "reprovar" com um token de uso único ligado à OS; o clique
   chama o endpoint. Simples, testável e sem interpretar texto.
3. **Atendente registra a decisão no sistema**: o cliente responde como quiser, e o
   atendente lança a decisão. Simples, mas cria trabalho manual e foge do board.

## Decisão

Modelar a decisão como **um único caso de uso** no `core` (aprovar ou reprovar o
orçamento da OS), com adaptadores de entrada intercambiáveis:

- **Na fase 1:** um endpoint REST público de decisão, acionado por links com token
  de uso único enviados no e-mail do orçamento. O token identifica a OS e expira
  depois de usado ou quando a OS sai de `AWAITING_APPROVAL`.
- **Depois, se necessário:** um adaptador de e-mail de entrada que chame o mesmo
  caso de uso, sem mudar o `core`.

O envio dos e-mails (orçamento e serviço finalizado) é uma porta de saída no `core`,
implementada em `infrastructure/plugin/clients`.

## Consequências

- **Positivas:** atende ao requisito de "disponibilizar" o orçamento e registrar a
  decisão; o `core` não depende do meio de resposta; fácil de testar e de
  demonstrar no vídeo.
- **Negativas / trade-offs:** diverge do board, onde o cliente responde ao e-mail;
  exige gerar, guardar e invalidar tokens; o endpoint é público e precisa de
  cuidado contra abuso.
- **Ações decorrentes:** escolher o provedor de envio (por exemplo, SMTP com
  Mailpit no Docker para desenvolvimento); definir o formato do token e sua
  expiração.

## Referências

- [Event Storming](../ddd/Event%20Storming%20-%20Pós-Tech.pdf), fluxos de criação da OS e de acompanhamento.
- [Fase 1 - Tech Challenge](../ddd/Fase%201%20-%20Tech%20Challenge.pdf): envio ou disponibilização do orçamento.
