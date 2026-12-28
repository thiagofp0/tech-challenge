# Architecture Decision Records (ADR)

Registro das decisões arquiteturais do projeto. Cada ADR descreve o contexto,
as opções consideradas, a decisão tomada e suas consequências.

## Como usar

1. Copie o [template.md](template.md) para `NNNN-titulo-em-kebab-case.md`, usando o próximo número livre.
2. Comece com status `Proposta`; após acordo da equipe, mude para `Aceita`.
3. Adicione a ADR ao índice abaixo.
4. ADRs aceitas não são reescritas. Se a decisão mudar, crie uma nova ADR e marque
   a antiga como `Substituída por ADR-NNNN`. Correções de redação são permitidas.

Status possíveis: `Proposta`, `Aceita`, `Rejeitada`, `Obsoleta`, `Substituída por ADR-NNNN`.

## Índice

| ADR | Título | Status | Data |
|---|---|---|---|
| [0001](0001-registrar-decisoes-com-adr.md) | Registrar decisões arquiteturais com ADRs | Aceita | 2026-12-03 |
| [0002](0002-arquitetura-hexagonal.md) | Arquitetura hexagonal com pacotes divididos por camada | Aceita | 2026-12-03 |
| [0003](0003-spring-data-jdbc.md) | Spring Data JDBC para persistência | Aceita | 2026-12-03 |
| [0004](0004-postgresql.md) | PostgreSQL como banco de dados | Aceita | 2026-12-03 |
| [0005](0005-idioma-do-codigo.md) | Código em inglês e documentação em português | Aceita | 2026-12-03 |
| [0006](0006-status-da-os-por-politicas.md) | Status da OS muda apenas por políticas de domínio | Aceita | 2026-12-03 |
| [0007](0007-consulta-de-status-pelo-cliente.md) | Consulta de status pelo cliente com CPF/CNPJ e placa, sem JWT | Aceita | 2026-12-03 |
| [0008](0008-jwt-nas-apis-administrativas.md) | JWT apenas nas APIs administrativas | Aceita | 2026-12-03 |
| [0009](0009-reserva-e-baixa-de-estoque.md) | Estoque com quantidade em mãos e reservada | Aceita | 2026-12-03 |
| [0010](0010-decisao-do-orcamento-por-email.md) | Decisão do cliente sobre o orçamento por e-mail, com endpoint alternativo | Aceita | 2026-12-03 |
| [0011](0011-padrao-de-erros-da-api.md) | Padrão de erros da API com ProblemDetail (RFC 9457) | Aceita | 2026-12-08 |
| [0012](0012-domain-driven-design.md) | Domain-Driven Design como abordagem obrigatória de modelagem | Aceita | 2026-12-08 |
| [0013](0013-cobertura-de-testes-com-jacoco.md) | Cobertura de testes com JaCoCo e mínimo de 80% no core | Aceita | 2026-12-08 |
| [0014](0014-pipeline-de-ci.md) | Pipeline de CI com GitHub Actions como check obrigatório da main | Aceita | 2026-12-08 |
| [0015](0015-valores-monetarios.md) | Valores monetários com 3 casas decimais, HALF_EVEN e moeda no domínio | Aceita | 2026-12-09 |
| [0016](0016-applications-e-services-no-core.md) | Applications com as regras de negócio e Services como ponte para a infraestrutura | Aceita | 2026-12-15 |
| [0017](0017-command-objects.md) | Command Objects como entrada das Applications | Aceita | 2026-12-15 |
| [0018](0018-paginacao-das-listagens.md) | Paginação das listagens com tipos próprios do core | Aceita | 2026-12-16 |
| [0019](0019-entidades-sem-operacoes.md) | Entidades imutáveis e sem operações; regras de transição na Application | Aceita | 2026-12-16 |
| [0020](0020-comandos-agrupados-por-assunto.md) | Command Objects agrupados em subpastas por assunto | Aceita | 2026-12-16 |
| [0021](0021-servico-do-catalogo-como-repair-job.md) | Serviço do catálogo traduzido como RepairJob | Aceita | 2026-12-16 |
| [0022](0022-diagnostico-iniciado-pelo-primeiro-item.md) | Diagnóstico iniciado pela inclusão do primeiro item da OS | Aceita | 2026-12-19 |
| [0023](0023-sufixos-dos-modelos-da-api.md) | Sufixos RequestModel e ResponseModel nos modelos da API | Aceita | 2026-12-20 |
| [0024](0024-transacao-entre-agregados-pela-application.md) | Transação entre agregados coordenada pela Application | Aceita | 2026-12-20 |
| [0025](0025-preco-congelado-na-inclusao-do-item.md) | Orçamento com o preço congelado na inclusão do item na OS | Aceita | 2026-12-20 |
| [0026](0026-envio-do-orcamento-por-email.md) | Envio do orçamento por e-mail após a gravação, com SMTP e token só como hash | Aceita | 2026-12-20 |
| [0027](0027-decisao-do-orcamento-e-reprovacao-finaliza-a-os.md) | Decisão do orçamento em páginas públicas, com a reprovação finalizando a OS | Aceita | 2026-12-20 |
| [0028](0028-fim-da-execucao-libera-reservas-nao-utilizadas.md) | Fim da execução libera as reservas não utilizadas | Aceita | 2026-12-20 |
| [0029](0029-regras-de-arquitetura-com-archunit.md) | Regras de arquitetura verificadas com ArchUnit | Aceita | 2026-12-22 |
| [0030](0030-historico-de-status-conferido-com-os-marcos.md) | Histórico de status como entidade interna conferida com os marcos | Aceita | 2026-12-22 |
| [0031](0031-eventos-de-dominio-da-os.md) | Eventos de domínio da OS publicados pela Application após a gravação | Aceita | 2026-12-23 |
| [0032](0032-applications-da-os-por-fase.md) | Applications da OS divididas por fase | Aceita | 2026-12-27 |
| [0033](0033-core-application-so-com-applications.md) | core/application só com Applications | Aceita | 2026-12-27 |
