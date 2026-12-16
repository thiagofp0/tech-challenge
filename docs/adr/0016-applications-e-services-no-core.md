# ADR-0016: Applications com as regras de negócio e Services como ponte para a infraestrutura

- **Status:** Aceita
- **Data:** 2026-12-15
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md), [ADR-0012](0012-domain-driven-design.md), issue #15 (login e emissão do JWT)

## Contexto

O primeiro caso de uso do projeto (o login do funcionário, issue #15) foi escrito
seguindo a ADR-0012: as regras ficavam na entidade (`Employee.authenticate`), o caso
de uso só orquestrava, e cada operação técnica tinha a sua própria porta
(`PasswordHasher`, `AccessTokenIssuer`, `EmployeeRepository`). Na revisão, ficou
claro que:

- o nome das classes não dizia o papel de cada uma na arquitetura (o que é caso de
  uso, o que é serviço, o que é porta);
- portas muito granulares, como `AccessTokenIssuer`, não comunicam nada do negócio;
- a entidade passava a receber serviços técnicos como parâmetro
  (`authenticate(rawPassword, passwordHasher)`) só para conferir uma regra do
  comando.

## Opções consideradas

1. **Manter a ADR-0012 como está**: regras no agregado, caso de uso só orquestra,
   uma porta por operação técnica. Contra: os problemas acima.
2. **Application com as regras e Service como ponte**: a Application concentra as
   regras de negócio do comando em termos do mundo real, e um Service por assunto
   faz a ponte com a infraestrutura.

## Decisão

Adotaremos **Applications e Services** no `core`, com sufixos obrigatórios.

- **Application** (`core/application`, sufixo `Application`, ex.: `AuthApplication`)
  é o caso de uso. Ela confere as **regras de negócio** do comando e fica só com a
  parte abstrata da regra: nunca esbarra em tecnologia e não recebe modelos da API
  nem do banco. Ela recebe um Command Object, já válido, montado pelo controller
  ([ADR-0017](0017-command-objects.md)). Estrutura típica de um método:
  1. a partir do comando, monta os objetos de domínio de que precisa; cada objeto
     (entidade, value object) valida a própria criação no construtor e lança
     `DomainException` se não atender;
  2. confere as regras de negócio do comando;
  3. chama o Service do assunto para o que depende de recurso externo (ex.:
     verificar se já existe um serviço com o mesmo nome);
  4. chama o Service para efetivar a operação (gravar, emitir, notificar).
- **Service** (`core/services`, sufixo `Service`, ex.: `AuthService`) é a **ponte
  entre o core e a infraestrutura**: uma interface no core com as operações técnicas
  de um assunto, implementada na infraestrutura por `<Nome>ServiceImpl` (ex.:
  `AuthServiceImpl`), que decide a ordem das operações técnicas e usa as tecnologias
  (banco, BCrypt, JWT, e-mail). A Application conhece o Service, mas não os detalhes
  da implementação.
- **Repositórios** continuam em `core/repositories`, implementados por classes com
  sufixo `Impl` (ADR-0002). Quem os usa são as implementações dos Services; a
  Application não acessa o repositório diretamente.
- **Objetos de domínio** (`core/domain/entities` e `core/domain/valueobjects`) garantem a própria validade na
  criação (construtor ou fábrica que valida, sem setters). Regras de um comando que
  dependem de contexto (existência, unicidade, estado de outro objeto, resultado de
  uma operação técnica) ficam na Application.

Exemplo, no login: `AuthApplication.authenticate` busca o funcionário pelo
`AuthService`, confere as regras (existe, está ativo, a senha confere pelo
`AuthService`) e pede ao `AuthService` o token de acesso. `AuthServiceImpl` usa o
`EmployeeRepository`, o BCrypt e o JWT.

## Consequências

- **Positivas:** o papel de cada classe fica claro pelo sufixo; as regras do
  negócio ficam num só lugar, legíveis sem conhecer a tecnologia; menos interfaces
  técnicas soltas no core.
- **Negativas / trade-offs:** as Applications ficam mais longas, e parte das regras
  que o DDD clássico colocaria no agregado passa para a Application. As implementações
  dos Services ficam na infraestrutura, fora da meta de cobertura do core
  (ADR-0013), e precisam de testes próprios.
- **Ações decorrentes:**
  - a ADR-0012 passa a valer com esta ressalva nos itens "Invariantes no domínio" e
    "Responsabilidades";
  - a árvore de pacotes da ADR-0002 e o `CLAUDE.md` refletem os novos papéis;
  - as Applications são registradas como beans em `plugin/config/core/CoreConfig`,
    já que o core não tem anotações do Spring.

## Referências

- [Linguagem ubíqua](../ddd/linguagem-ubiqua.md).
- Issue #15: login e emissão do JWT.
