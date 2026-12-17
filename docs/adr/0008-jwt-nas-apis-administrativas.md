# ADR-0008: JWT apenas nas APIs administrativas

- **Status:** Aceita
- **Data:** 2026-12-03
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0007](0007-consulta-de-status-pelo-cliente.md), [ADR-0010](0010-decisao-do-orcamento-por-email.md)

## Contexto

O desafio exige autenticação JWT nas APIs administrativas. Os usuários internos são
o atendente, o mecânico e o administrador, que operam cadastros, ordens de serviço
e estoque. O cliente não tem conta no sistema e só usa a consulta de status
([ADR-0007](0007-consulta-de-status-pelo-cliente.md)) e, eventualmente, a resposta
ao orçamento ([ADR-0010](0010-decisao-do-orcamento-por-email.md)).

## Opções consideradas

1. **JWT em todas as APIs**: obrigaria o cliente a ter login, o que não existe no
   domínio.
2. **Provedor de identidade externo (OAuth2/OIDC, como Keycloak)**: robusto, mas
   adiciona um serviço a mais para configurar e subir só para atender ao desafio.
3. **JWT emitido pela própria aplicação, só nas APIs administrativas**: um
   endpoint de login emite o token, e as APIs administrativas o validam.

## Decisão

A aplicação **emite e valida o próprio JWT**:

- um endpoint público de login autentica o usuário interno e devolve o token;
- todas as APIs administrativas (CRUDs de clientes, veículos, serviços do catálogo
  e peças/insumos; operações sobre a OS; métricas) exigem o token;
- ficam públicas apenas o login, a consulta de status do cliente, o adaptador de
  entrada da decisão do orçamento e a documentação OpenAPI;
- o token carrega o papel do usuário (atendente, mecânico, administrador), para
  permitir autorização por papel.

A configuração de segurança fica em `infrastructure/plugin/config`; o `core` não
conhece JWT.

## Consequências

- **Positivas:** atende ao requisito sem depender de serviço externo; a aplicação
  continua stateless.
- **Negativas / trade-offs:** a aplicação passa a guardar usuários e senhas
  (com hash) e a gerir a chave de assinatura; sem revogação de token antes da
  expiração.
- **Ações decorrentes:**
  - ~~trocar `spring-boot-starter-security-oauth2-client` (login num provedor
    externo) por `spring-boot-starter-security-oauth2-resource-server` (validação
    de JWT)~~: feito em 2026-12-03, incluindo o starter de testes;
  - ~~ler a chave de assinatura de variável de ambiente e documentá-la no
    `.env.example`, sem versionar segredos~~: feito em 2026-12-08 (issue #8), com
    `JWT_SECRET` e `JWT_EXPIRATION` mapeadas em `app.security.jwt.*`; a emissão e a
    validação do token, que as consomem, ficam para as issues #15 e #16;
  - ~~emitir o token no login~~: feito em 2026-12-15 (issue #15). `POST /auth/token`
    autentica o funcionário (`Employee`, tabela `app_user`) e devolve um JWT HS256
    com `sub` = id do funcionário e as claims `role`, `username` e `name`. A
    aplicação não sobe sem `JWT_SECRET` com pelo menos 32 bytes. Falha de login
    responde 401 com a mesma mensagem em todos os casos (ADR-0011);
  - ~~validar o token nas APIs administrativas~~: feito em 2026-12-17 (issue #16).
    A cadeia padrão (`ApiSecurityConfig`) é um resource server que aceita só JWT
    HS256 assinado com `JWT_SECRET`, com `iss` = `autorepair` e dentro da validade;
    token ausente, malformado, de outra chave, de outro emissor ou vencido responde
    401 `ProblemDetail`. O `sub` vira o principal e a claim `role` vira a authority
    `ROLE_<papel>`. O login tem cadeia própria e continua público mesmo com um
    `Authorization` vencido;
  - os endpoints públicos que ainda não existem (consulta de status pelo cliente,
    issue #37, e decisão do orçamento, issue #31) liberam o próprio caminho numa
    cadeia de filtros dedicada, como a do login, quando forem implementados;
  - na fase 1 as APIs administrativas exigem só autenticação: qualquer funcionário
    ativo no momento do login acessa todas elas. Quais papéis podem executar cada
    operação fica para uma ADR futura, se necessário; a authority `ROLE_<papel>` já
    está no token validado.

## Referências

- [Fase 1 - Tech Challenge](../ddd/Fase%201%20-%20Tech%20Challenge.pdf): autenticação JWT nas APIs administrativas.
- Spring Security, OAuth 2.0 Resource Server JWT: <https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html>.
