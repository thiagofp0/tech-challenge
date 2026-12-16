# ADR-0021: Serviço do catálogo traduzido como RepairJob

- **Status:** Aceita
- **Data:** 2026-12-16
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0005](0005-idioma-do-codigo.md) (altera um termo do glossário), [ADR-0016](0016-applications-e-services-no-core.md), issue #20 (catálogo de serviços)

## Contexto

O glossário da [ADR-0005](0005-idioma-do-codigo.md) traduz "Serviço do catálogo"
como `RepairService`. Pela [ADR-0016](0016-applications-e-services-no-core.md), a
ponte entre o core e a infraestrutura de cada assunto é uma interface com sufixo
`Service`, implementada por uma classe com sufixo `ServiceImpl`. Ao implementar o
catálogo (issue #20), os dois se juntaram em `RepairServiceService` e
`RepairServiceServiceImpl`. Quem lê não sabe qual "Service" é o conceito de negócio
e qual é o mecanismo técnico.

A tabela `repair_service` e a coluna `service_order_service.repair_service_id` já
existiam (migrations `V4` e `V7`), mas nenhum código as lia ainda.

## Opções consideradas

1. **Manter `RepairService`**: segue o glossário original, mas aceita os nomes
   duplicados em todas as classes do assunto.
2. **`RepairJob`**: em inglês automotivo, *job* é a unidade de trabalho da oficina
   ("brake job", "oil change job"). Não termina em `Service` e não colide com nada,
   mas a palavra fica diferente de "serviço", o que o glossário resolve.
3. **`LaborOperation`**: termo técnico de orçamentos automotivos (mão de obra), mas
   se afasta da linguagem ubíqua, que fala sempre em "serviço".
4. **`ServiceCatalogItem`**: perto do português e espelha `InventoryItem`, mas os
   Services continuam com o nome duplicado (`ServiceCatalogItemService`).

## Decisão

Adotaremos **`RepairJob`** como tradução de "Serviço do catálogo", no lugar de
`RepairService`. O banco acompanha o código: a migration
`V13__rename_repair_service_to_repair_job.sql` renomeia a tabela para `repair_job`, a
coluna para `service_order_service.repair_job_id` e as constraints e índices
correspondentes. Os demais termos do glossário da ADR-0005 continuam valendo.

A linguagem ubíqua não muda: em português o conceito continua sendo "Serviço do
catálogo". A entidade interna da OS que guarda o serviço adicionado (tabela
`service_order_service`) não é afetada; seu nome é assunto da issue #27.

## Consequências

- **Positivas:** as classes do assunto têm nomes sem ambiguidade (`RepairJob`,
  `RepairJobApplication`, `RepairJobService`, `RepairJobServiceImpl`,
  `RepairJobRepository`); código e banco usam o mesmo vocabulário.
- **Negativas / trade-offs:** a tradução do conceito deixa de ser literal, e quem lê
  o código depende do glossário para ligar `RepairJob` a "serviço"; a rota da API
  passa a ser `/repair-jobs`.
- **Ações decorrentes:** glossário do [CLAUDE.md](../../CLAUDE.md) e
  [notas de DDD](../ddd/infos-ddd.md) atualizados para `RepairJob`;
  [modelo de dados](../modelo-de-dados.md) atualizado com a tabela `repair_job` e a
  migration `V13`.

## Referências

- [docs/ddd/linguagem-ubiqua.md](../ddd/linguagem-ubiqua.md), seção "Catálogo de Serviços"
- [docs/modelo-de-dados.md](../modelo-de-dados.md), tabela 3
