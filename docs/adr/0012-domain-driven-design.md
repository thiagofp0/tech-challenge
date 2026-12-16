# ADR-0012: Domain-Driven Design como abordagem obrigatória de modelagem

- **Status:** Aceita (revista em parte pelas [ADR-0016](0016-applications-e-services-no-core.md) e [ADR-0019](0019-entidades-sem-operacoes.md))
- **Data:** 2026-12-08
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0002](0002-arquitetura-hexagonal.md), [ADR-0003](0003-spring-data-jdbc.md), [ADR-0005](0005-idioma-do-codigo.md), [ADR-0006](0006-status-da-os-por-politicas.md), [ADR-0011](0011-padrao-de-erros-da-api.md)

## Contexto

O domínio foi levantado com Event Storming e descrito na
[linguagem ubíqua](../ddd/linguagem-ubiqua.md): agregados (`Customer`, `Vehicle`,
`ServiceOrder`, `InventoryItem`), comandos, eventos, políticas e modelos de
leitura. A arquitetura hexagonal ([ADR-0002](0002-arquitetura-hexagonal.md)) isola
o núcleo da tecnologia, e o Spring Data JDBC ([ADR-0003](0003-spring-data-jdbc.md))
persiste por agregado. Nenhuma dessas decisões, porém, diz **como** o código do
núcleo deve ser modelado.

Sem uma regra explícita, o risco é o modelo anêmico: entidades só com getters e
setters, regras espalhadas em serviços, controllers e SQL, nomes que se afastam da
linguagem do negócio e status alterados diretamente. Isso contradiz o Event
Storming e dificulta os testes unitários de regras exigidos pelo desafio.

## Opções consideradas

1. **Modelo anêmico com serviços transacionais**: simples e familiar, mas as regras
   ficam fora do domínio, duplicadas e difíceis de testar isoladamente.
2. **DDD tático aplicado a todo o código do núcleo**: o modelo segue a linguagem
   ubíqua e o Event Storming, e as regras ficam nos agregados e value objects. Exige
   mais classes (value objects, eventos) e disciplina para não "furar" o agregado.

## Decisão

Adotaremos Domain-Driven Design como abordagem obrigatória para tudo o que for
desenvolvido no repositório. As regras práticas estão na seção "Domain-Driven
Design" do [CLAUDE.md](../../CLAUDE.md); em resumo:

- **Linguagem ubíqua:** nomes de classes, métodos, eventos e endpoints vêm do
  glossário e do Event Storming; métodos são nomeados pelo comando de negócio, não
  por verbos de CRUD. Termo novo entra na linguagem ubíqua na mesma mudança.
- **Agregados:** só a raiz é acessada de fora; entidades internas mudam por métodos
  da raiz; outros agregados são referenciados só por id; um repositório por raiz.
- **Invariantes no domínio:** toda regra de negócio é verificada no agregado ou no
  value object e viola com `DomainException`; sem setters públicos, criação por
  construtor ou fábrica que valida. *Revisto pela
  [ADR-0016](0016-applications-e-services-no-core.md): o objeto de domínio garante a
  própria validade na criação; as regras de um comando que dependem de contexto
  ficam na Application.* *Revisto pela
  [ADR-0019](0019-entidades-sem-operacoes.md): as entidades são imutáveis e sem
  operações; as regras de transição também ficam na Application, que cria a nova
  instância com o estado resultante.*
- **Value objects** imutáveis e autovalidados para `Money`, `LicensePlate`,
  documento do cliente, quantidades etc., em vez de tipos primitivos.
- **Eventos e políticas:** eventos no passado; status só muda por política
  ([ADR-0006](0006-status-da-os-por-politicas.md)).
- **Responsabilidades:** casos de uso só orquestram; regra que envolve mais de um
  agregado vai para serviço de domínio; controllers, mappers e repositórios não têm
  regra de negócio. *Revisto pela
  [ADR-0016](0016-applications-e-services-no-core.md): os casos de uso são
  Applications e conferem as regras de negócio; os Services fazem a ponte com a
  infraestrutura.*
- **Transações:** preferencialmente um agregado por transação; quando o desafio
  exige atomicidade entre agregados (uso de peça + baixa de estoque), o caso de uso
  coordena os dois numa única transação, com a justificativa registrada.
- **Modelo de domínio separado** dos modelos de persistência e de API.

## Consequências

- **Positivas:** o código reflete o Event Storming e pode ser discutido com a mesma
  linguagem; regras concentradas e testáveis sem Spring nem banco, o que ajuda na
  meta de 80% de cobertura dos domínios críticos; estados inválidos não são
  representáveis.
- **Negativas / trade-offs:** mais classes (value objects, eventos, mappers) e mais
  código de construção; atomicidade entre agregados precisa ser justificada caso a
  caso.
- **Ações decorrentes:**
  - revisar cada mudança contra as regras do `CLAUDE.md` (o comando `/start-issue`
    inclui essa verificação no plano e na revisão final);
  - manter `docs/ddd/linguagem-ubiqua.md` atualizado junto com o código;
  - incluir no teste de ArchUnit previsto na [ADR-0002](0002-arquitetura-hexagonal.md)
    regras que reforcem o modelo, por exemplo: `core/domain/entities` e
    `core/domain/valueobjects` sem anotações de
    persistência ou JSON.

## Referências

- Eric Evans, *Domain-Driven Design: Tackling Complexity in the Heart of Software* (2003).
- Vaughn Vernon, *Implementing Domain-Driven Design* (2013), regras de design de agregados.
- [Linguagem ubíqua](../ddd/linguagem-ubiqua.md) e [Event Storming](../ddd/Event%20Storming%20-%20Pós-Tech.pdf).
