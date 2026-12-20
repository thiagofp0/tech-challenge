# ADR-0026: Envio do orçamento por e-mail após a gravação, com SMTP e token só como hash

- **Status:** Aceita
- **Data:** 2026-12-20
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0006](0006-status-da-os-por-politicas.md) (efeitos externos fora da transação), [ADR-0010](0010-decisao-do-orcamento-por-email.md) (decisão por links com token), [ADR-0016](0016-applications-e-services-no-core.md), [ADR-0025](0025-preco-congelado-na-inclusao-do-item.md), issue #30 (envio do orçamento), issue #31 (registro da decisão), issue #39 (eventos de domínio), Event Storming, fluxos 1.5 e 2

## Contexto

Quando o orçamento é gerado no fim do diagnóstico, a política "Quando orçamento da OS é
gerado, enviar notificação para o email do cliente solicitando aprovação" manda o
orçamento ao cliente pelo provedor de e-mail. A ADR-0010 decidiu que o e-mail traz links
de aprovar e reprovar com um token de uso único, que leva a um endpoint público (issue
#31). A issue #30 deixou em aberto:

- qual provedor usar na fase 1;
- se o envio acontece na transação do fim do diagnóstico ou depois dela.

Também ficou para decidir como o token expira e como os links se comportam. Leitores de
e-mail e antivírus costumam abrir os links de uma mensagem sozinhos, com GET, para
verificar se são seguros. Um link que aprovasse o orçamento direto seria acionado sem o
cliente clicar.

## Opções consideradas

Provedor:

1. **SMTP com o Mailpit no docker-compose**: o Mailpit recebe por SMTP e mostra as
   mensagens numa interface web, sem entregá-las. Em produção basta apontar para um SMTP
   real pelas variáveis de ambiente.
2. **Só log**: mais simples, mas não demonstra um envio real.

Momento do envio:

1. **Depois da gravação, com a falha registrada**: a Application grava a OS e só então
   chama o envio. Uma falha do provedor não desfaz o fim do diagnóstico.
2. **Na mesma transação**: uma falha desfaz o fim do diagnóstico. Um SMTP fora do ar
   impediria a oficina de trabalhar, e o e-mail poderia sair mesmo se o commit falhasse.
3. **Assíncrono por evento de domínio**: o caminho da issue #39, que ainda não existe.

## Decisão

Adotaremos o SMTP com o Mailpit e o envio depois da gravação.

- `ServiceOrderApplication.finishDiagnosis` lê o cliente e o veículo da OS, grava a OS
  (status, fim do diagnóstico e orçamento) e depois chama
  `QuoteNotificationService.sendQuoteForApproval`. O resultado (`FinishDiagnosisResult`)
  diz se o provedor aceitou o e-mail, e a API o devolve em `quoteEmailSent`.
- Uma falha no envio é registrada no log e não desfaz nada. O reenvio do orçamento fica
  para uma issue futura.
- O `QuoteNotificationServiceImpl` gera o token, grava o hash, monta o e-mail em
  português e o entrega pelo `EmailClient` (`JavaMailSender`). Os timeouts do SMTP são
  de 5 segundos, para um provedor fora do ar não segurar a requisição.
- **Token de decisão:** 256 bits de um `SecureRandom`, em base64url (43 caracteres).
  Só o hash SHA-256 é gravado, em `quote.decision_token_hash`, como uma senha. O token é
  uma credencial do cliente e não faz parte do modelo de domínio: o hash é gravado à
  parte pelo `ServiceOrderRepository.saveQuoteDecisionTokenHash` e preservado quando a
  OS é gravada de novo. O token vale enquanto o orçamento estiver `PENDING`, sem prazo:
  o cliente pode demorar dias para responder.
- **Links de decisão:** `{APP_PUBLIC_URL}/quote-decisions/{token}?decision=APPROVED` e
  `...?decision=REJECTED`, com os valores do `QuoteStatus`. Abrir o link (GET) só mostra
  o resumo e pede a confirmação; a decisão é registrada pelo POST da confirmação (issue
  #31). Assim, um leitor de e-mail que abre os links sozinho não decide nada.
- Configuração: `spring.mail.*` (`MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`,
  `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS`) e `app.notification.*`
  (`APP_PUBLIC_URL`, `MAIL_FROM`), documentados no `.env.example`.

## Consequências

- **Positivas:** o fim do diagnóstico não depende do provedor de e-mail; o envio pode ser
  demonstrado no Mailpit (http://localhost:8025); um vazamento do banco não expõe tokens
  válidos; os links resistem a leitores que abrem links sozinhos.
- **Negativas / trade-offs:** se o envio falhar, o cliente não recebe o orçamento até
  existir um reenvio; o funcionário só fica sabendo pela resposta da API. O envio
  síncrono acrescenta o tempo do SMTP à requisição (até 5 segundos se o provedor não
  responder). A decisão pelo link exige dois passos do cliente.
- **Ações decorrentes:** a issue #31 implementa a página de confirmação (GET) e o
  registro da decisão (POST), procurando a OS pelo hash do token; criar uma issue para o
  reenvio do orçamento; a issue #39 pode trocar a chamada direta por um evento sem mudar
  o `QuoteNotificationService`.

## Atualização (issue #101)

O aviso de OS finalizada ("Quando o serviço é Finalizado, o cliente é notificado por
email", fluxo 1.9) segue a mesma decisão: sai depois da gravação da OS finalizada, pelo
mesmo `EmailClient` e com a mesma configuração, e uma falha só fica no log. Para as
duas notificações ao cliente ficarem na mesma porta, `QuoteNotificationService` passou a
se chamar `CustomerNotificationService`, com `sendQuoteForApproval` e
`notifyServiceOrderFinished`. A implementação passou a se chamar
`CustomerNotificationServiceImpl`, e as propriedades, `CustomerNotificationProperties`.
Hoje só a reprovação do orçamento (ADR-0027) finaliza a OS; o fim da execução (issues #32
e #34) vai chamar o mesmo método.

Na issue #32, `ServiceOrderApplication.finishExecution` passou a chamar
`notifyServiceOrderFinished` depois de gravar a OS finalizada, e a API devolve o
resultado em `finishedOrderEmailSent` (ADR-0028).

## Referências

- [Event Storming](../ddd/Event%20Storming%20-%20Pós-Tech.pdf), fluxos de criação da OS e de acompanhamento.
- [Mailpit](https://mailpit.axllent.org/).
