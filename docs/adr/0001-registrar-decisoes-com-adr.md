# ADR-0001: Registrar decisões arquiteturais com ADRs

- **Status:** Aceita
- **Data:** 2026-12-03
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** —

## Contexto

O projeto é desenvolvido em equipe, ao longo de várias fases do Tech Challenge, e
será avaliado também pelas justificativas técnicas (o desafio exige, por exemplo,
justificar a escolha do banco de dados no README). Várias decisões já foram tomadas
em conversas e no Event Storming (arquitetura, persistência, autenticação, regras de
status da OS), mas estão espalhadas e sem o registro do motivo e das alternativas
descartadas. Sem esse registro, decisões são rediscutidas ou revertidas sem querer.

## Opções consideradas

1. **Não documentar formalmente**: sem custo, mas o conhecimento fica na memória
   das pessoas e se perde entre fases.
2. **Documento único de arquitetura**: fácil de achar, mas tende a ser reescrito,
   perdendo o histórico de por que algo mudou.
3. **ADRs (um arquivo por decisão, versionado no repositório)**: leve, revisável
   em pull request, preserva o histórico porque decisões substituídas continuam
   registradas.

## Decisão

Adotaremos ADRs no formato de Michael Nygard, com as seções "Opções consideradas"
e "Referências" do MADR, em `docs/adr`:

- Um arquivo por decisão, nomeado `NNNN-titulo-em-kebab-case.md`, escrito em português.
- Modelo em [template.md](template.md) e índice em [README.md](README.md).
- ADRs aceitas são imutáveis; mudanças de decisão geram nova ADR que substitui a anterior.
- Toda decisão que afete a estrutura do código, a persistência, a segurança, as
  integrações externas ou as regras centrais do domínio deve ter uma ADR.

## Consequências

- **Positivas:** decisões e seus motivos ficam rastreáveis e revisáveis em PR;
  o material serve de base para o README e para a apresentação do desafio.
- **Negativas / trade-offs:** custo de escrita a cada decisão relevante; risco de
  o índice ficar desatualizado se não for mantido junto com cada nova ADR.
- **Ações decorrentes:** registrar como ADR as decisões já tomadas e descritas no
  [CLAUDE.md](../../CLAUDE.md) (Spring Data JDBC, PostgreSQL, idioma do código,
  mudanças de status por políticas, consulta do cliente sem JWT, JWT nas APIs
  administrativas, reserva de estoque, aprovação do orçamento por e-mail).

## Referências

- Michael Nygard, *Documenting Architecture Decisions* (2011).
- MADR: Markdown Any Decision Records, <https://adr.github.io/madr/>.
