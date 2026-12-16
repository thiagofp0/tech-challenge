# ADR-0002: Arquitetura hexagonal com pacotes divididos por camada

- **Status:** Aceita (com a exceção da [ADR-0020](0020-comandos-agrupados-por-assunto.md) para `domain/commands`)
- **Data:** 2026-12-03
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0001](0001-registrar-decisoes-com-adr.md)

## Contexto

O domínio (clientes, veículos, ordens de serviço, orçamentos e estoque de peças e
insumos) tem regras de negócio relevantes, definidas na
[linguagem ubíqua](../ddd/linguagem-ubiqua.md) e no Event Storming: transições de
status da OS disparadas por políticas, geração do orçamento ao fim do diagnóstico,
reserva e baixa de estoque, notificações ao cliente.

Essas regras precisam:

- ser testáveis de forma isolada, já que o desafio exige testes unitários e ao menos
  80% de cobertura nos domínios críticos;
- não depender de detalhes de framework, banco ou do provedor de e-mail, que é um
  sistema externo usado tanto para saída (notificações) quanto para entrada
  (resposta do cliente ao orçamento), com o mecanismo de entrada ainda em aberto.

## Opções consideradas

1. **Arquitetura em camadas tradicional (controller → service → repository)**:
   simples e familiar, mas a lógica de negócio tende a depender diretamente de
   Spring e da persistência, dificultando testes isolados e a troca de adaptadores.
2. **Hexagonal com pacotes divididos por contexto delimitado** (`customer/`,
   `serviceorder/`, `inventory/`, cada um com suas camadas): deixa as fronteiras de
   contexto visíveis, mas multiplica pacotes e adaptadores entre contextos num
   projeto ainda pequeno. Foi considerada e descartada.
3. **Hexagonal com pacotes divididos apenas por camada (`core` e `infrastructure`)**:
   o núcleo fica isolado da tecnologia, com uma estrutura única e previsível.

## Decisão

Adotaremos arquitetura hexagonal (portas e adaptadores), com pacotes divididos
**apenas por camada**, sem subpacotes por contexto, sob `com.techchallenge.autorepair`:

```text
core/                         # núcleo: regras de negócio, sem dependência de tecnologia
  domain/commands/<assunto>   # Command Objects (sufixo Command): entrada autovalidada das Applications (ADR-0017), em subpastas por assunto (ADR-0020)
  domain/entities             # entidades, com identidade: raízes de agregado e entidades internas
  domain/valueobjects         # value objects imutáveis, iguais por valor
  domain/enums                # enumerações do domínio (status da OS, tipo de item etc.)
  application                 # Applications (sufixo Application): casos de uso com as regras de negócio (ADR-0016)
  repositories                # interfaces das portas de persistência (um repositório por raiz de agregado)
  services                    # Services (sufixo Service): ponte com a infraestrutura, implementados por *ServiceImpl (ADR-0016)
infrastructure/               # adaptadores: tudo que depende de tecnologia
  controllers                 # adaptadores REST de entrada
  dto/api/requestmodel        # corpos de requisição da API (o que o cliente envia)
  dto/api/responsemodel       # corpos de resposta da API (o que a API devolve)
  dto/database                # modelos de persistência
  mappers                     # conversão domínio ↔ request/response models ↔ modelos de banco
  plugin/clients              # clientes de sistemas externos (provedor de e-mail)
  plugin/repositories         # implementações das portas de persistência
  plugin/config               # toda a configuração Spring
```

Regras:

- `core` não depende de `infrastructure`, Spring nem frameworks de persistência.
- As portas são interfaces em `core`; as implementações ficam em `infrastructure`.
- As portas de persistência ficam em `core/repositories` (decidido em 2026-12-15,
  issue #15). Toda classe que implementa uma interface desse pacote tem o sufixo
  `Impl` (ex.: `JdbcEmployeeRepositoryImpl`).
- Entidades (com identidade, iguais pelo id) ficam em `core/domain/entities`, e value
  objects (imutáveis, iguais pelo valor) em `core/domain/valueobjects`. Não há pasta
  genérica `models` (decidido em 2026-12-15, issue #15).
- As políticas de negócio (transições de status, geração do orçamento, reserva,
  liberação e baixa de estoque, notificações ao cliente) ficam em `core`.
- O provedor de e-mail é um adaptador de saída (notificações) e de entrada
  (aprovação ou reprovação do orçamento). Um endpoint REST para a decisão do
  cliente seria outro adaptador de entrada para o mesmo caso de uso.
- Configuração Spring fica exclusivamente em `infrastructure/plugin/config`.

## Consequências

- **Positivas:** domínio e casos de uso testáveis sem Spring nem banco;
  adaptadores (e-mail, persistência, REST) trocáveis sem mexer nas regras; uma
  única convenção de pacotes, simples de seguir.
- **Negativas / trade-offs:** mais classes e mapeamentos (domínio ↔ modelos da API ↔
  modelos de banco); classes de contextos diferentes ficam lado a lado em cada pacote, e a
  separação entre contextos depende de disciplina, não da estrutura.
- **Ações decorrentes:** criar um teste de arquitetura com ArchUnit que garanta
  que nenhuma classe de `core` importe `org.springframework`, frameworks de
  persistência ou classes de `infrastructure`, mantendo o núcleo agnóstico à
  tecnologia empregada.

## Referências

- Alistair Cockburn, *Hexagonal Architecture* (2005).
- [Linguagem ubíqua](../ddd/linguagem-ubiqua.md) e [Event Storming](../ddd/Event%20Storming%20-%20Pós-Tech.pdf).
