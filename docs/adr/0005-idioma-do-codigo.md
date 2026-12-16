# ADR-0005: Código em inglês e documentação em português

- **Status:** Aceita
- **Data:** 2026-12-03
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0021](0021-servico-do-catalogo-como-repair-job.md) (troca o termo de "Serviço do catálogo" para `RepairJob`)

## Contexto

O domínio foi modelado em português (Event Storming e
[linguagem ubíqua](../ddd/linguagem-ubiqua.md)), e a documentação e a entrega do
Tech Challenge são em português. O código, porém, usa frameworks, bibliotecas e
convenções em inglês. Misturar os dois idiomas no código gera nomes híbridos
(`getOrdemServico`, `ClienteRepository`) e inconsistência.

## Opções consideradas

1. **Tudo em português**: aproxima o código da linguagem ubíqua, mas cria nomes
   híbridos com os frameworks e acentos que não podem ser usados em
   identificadores.
2. **Tudo em inglês, inclusive a documentação**: consistente, mas afasta a
   documentação do negócio e da entrega, que são em português.
3. **Código em inglês, documentação em português, com glossário de tradução**: o
   código fica consistente com o ecossistema, e o glossário mantém a ligação com a
   linguagem ubíqua.

## Decisão

Todo o código fica **em inglês**: pacotes, classes, métodos, variáveis, tabelas e
colunas do banco, nomes de migrations e valores de enums. A documentação (linguagem
ubíqua, ADRs, README, plano) fica **em português**. A tradução dos termos do domínio
segue um glossário único:

| Português | Inglês |
|---|---|
| Cliente | `Customer` |
| Veículo | `Vehicle` |
| Ordem de Serviço (OS) | `ServiceOrder` |
| Orçamento | `Quote` |
| Peça/Insumo | `InventoryItem` (tipo `PART` / `SUPPLY`) |
| Serviço do catálogo | `RepairService` |
| CPF/CNPJ | `documentNumber` + `documentType` (enum `DocumentType`: `CPF` / `CNPJ`) |
| Placa | `LicensePlate` |
| Dinheiro | `Money` |

Status da OS: `RECEIVED`, `IN_DIAGNOSIS`, `AWAITING_APPROVAL`, `IN_PROGRESS`,
`FINISHED`, `DELIVERED`.

## Consequências

- **Positivas:** código consistente com o ecossistema Java/Spring; um único nome
  para cada conceito do domínio.
- **Negativas / trade-offs:** quem lê o código precisa do glossário para ligar os
  nomes à linguagem ubíqua; mensagens exibidas ao usuário (erros da API, e-mails)
  precisam ser pensadas à parte.
- **Ações decorrentes:** novos termos do domínio entram primeiro no glossário,
  mantido no [CLAUDE.md](../../CLAUDE.md) e nas
  [notas de DDD](../ddd/infos-ddd.md), e só depois no código.

## Referências

- [Linguagem ubíqua](../ddd/linguagem-ubiqua.md).
