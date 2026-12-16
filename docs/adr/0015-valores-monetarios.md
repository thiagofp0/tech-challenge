# ADR-0015: Valores monetários com 3 casas decimais, HALF_EVEN e moeda no domínio

- **Status:** Aceita
- **Data:** 2026-12-09
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0003](0003-spring-data-jdbc.md), [ADR-0009](0009-reserva-e-baixa-de-estoque.md), [ADR-0012](0012-domain-driven-design.md), issue #13

## Contexto

Preços de serviços e de peças/insumos, e os totais do orçamento, são calculados
no domínio (ADR-0012), que pede um value object `Money` em vez de `BigDecimal`
solto. O modelo de dados inicial guardava dinheiro em `NUMERIC(12,2)`, sempre em
reais. Na issue #13 a equipe definiu que:

- os valores usam `decimal(10,3)`, a mesma escala das quantidades de estoque
  (ADR-0009), que podem ser fracionadas;
- pode haver valores em outra moeda além do real.

## Opções consideradas

1. **2 casas, sempre em reais:** simples e igual ao banco inicial, mas perde
   precisão em preços unitários fracionados e fecha a porta para outras moedas.
2. **3 casas, `HALF_EVEN`, moeda no domínio, sem persistir a moeda agora:** o
   domínio já trata a moeda e recusa misturá-las; o banco muda só a escala.
3. **3 casas e moeda persistida em todas as tabelas já:** completo, mas adiciona
   colunas que nenhum caso de uso usa ainda.

## Decisão

Adotaremos a opção 2.

- `Money` (`core/domain/valueobjects`) é um `record` com `BigDecimal amount` e
  `java.util.Currency currency`. O valor é guardado com 3 casas decimais e
  arredondamento `HALF_EVEN` (bancário), aplicado na construção e em toda
  operação. A moeda padrão é BRL.
- O valor não pode ser negativo, como nos `CHECK (... >= 0)` do banco. O sinal é
  conferido antes do arredondamento, então `-0,0004` é recusado (issue #14). Uma
  subtração que daria negativo lança `DomainException`.
- Somar ou subtrair valores em moedas diferentes lança `DomainException`. Não há
  conversão de câmbio.
- As colunas de dinheiro passam a `NUMERIC(10,3)` (migration
  `V11__change_money_columns_scale.sql`), a mesma escala do `Money`.

## Consequências

- **Positivas:** preços unitários fracionados não perdem precisão; o cálculo do
  orçamento fica num único lugar e não mistura moedas; dois `Money` com o mesmo
  valor são iguais independentemente da escala de entrada.
- **Negativas / trade-offs:** `NUMERIC(10,3)` limita o valor a 9.999.999,999, o
  que basta para uma oficina. A exibição ao cliente precisa formatar para 2
  casas. A moeda não é persistida, então todo valor gravado hoje é BRL.
- **Ações decorrentes:** os mappers convertem `NUMERIC` ↔ `Money` assumindo BRL
  até que uma migration adicione a coluna de moeda, o que deve acontecer antes do
  primeiro caso de uso que grave valores em outra moeda.

## Referências

- [docs/modelo-de-dados.md](../modelo-de-dados.md)
- Issue #13: objetos de valor compartilhados
