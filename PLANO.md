# Plano do Projeto: Tech Challenge Fase 1 (Oficina Mecânica)

**Stack:** Java 21 + Spring Boot + PostgreSQL (somente back-end; sem front-end no escopo)
**Prazo oficial:** 19/01 · **Meta interna de entrega:** 09/01
**Fluxo de trabalho:** uma branch por task, PR obrigatório para a `main` (autorrevisão do diff antes do merge)

## Cronograma

| Fase | Período | Foco |
|---|---|---|
| 0 | 30/11 a 02/12 | Fundação e organização |
| 1 | 30/11 a 09/12 | Modelagem DDD |
| 2 | 03/12 a 09/12 | Esqueleto técnico |
| 3 | 10/12 a 16/12 | Segurança e cadastros |
| 4 | 17/12 a 30/12 | Núcleo da Ordem de Serviço |
| 5 | 28/12 a 02/01 | Estoque e tempo médio |
| 6 | 02/01 a 06/01 | Qualidade e vulnerabilidades |
| 7 | 04/01 a 07/01 | Documentação e README |
| 8 | 07/01 a 09/01 | Vídeo e PDF de entrega |
| Buffer | 10/01 a 19/01 | Revisão e correções |

> Recesso de fim de ano (24/12 a 01/01): produtividade reduzida. O núcleo da OS deve estar fechado antes dele.

---

## Fase 0: Fundação e organização

- [x] Confirmar a stack (Java + Spring Boot + PostgreSQL; React fora do escopo)
- [x] Criar o repositório público no GitHub
- [x] Ativar a proteção da branch `main` (só via Pull Request)
- [x] Definir o fluxo de trabalho: uma branch por task, PR obrigatório
- [x] Criar este plano de acompanhamento (`PLANO.md`)
- [ ] Reunir os dados para a primeira página do PDF: nome completo, RM e usuário do Discord
- [x] Perguntar no Discord sobre o número do grupo e o procedimento para trabalho individual
- [x] Commitar o `PLANO.md` no repositório (via PR)

## Fase 1: Modelagem DDD

- [x] Fechar o Event Storming do fluxo de **criação da OS**
- [x] Fechar o Event Storming do **acompanhamento da OS**
- [x] Fechar o Event Storming da **gestão de peças e insumos**
- [x] Listar eventos de domínio, comandos, atores e políticas/regras de negócio
- [x] Definir agregados, entidades e objetos de valor
- [x] Identificar os bounded contexts (ou justificar que há um só)
- [x] Definir a máquina de estados da OS e as regras de transição entre status
- [ ] Decidir o momento da baixa de estoque (aprovação do orçamento ou início da execução)
- [ ] Produzir os diagramas pedidos na disciplina de DDD
- [x] Escrever a linguagem ubíqua e o glossário dos principais termos
- [x] Garantir que o link do Miro (ou equivalente) abre sem pedir permissão
- [x] Exportar a documentação para `docs/ddd/` (PDF ou imagens)

## Fase 2: Esqueleto técnico

- [x] Gerar o projeto base e a estrutura de pastas por domínio e camadas
- [x] Configurar o banco de dados e as migrations (Flyway)
- [x] Escrever a justificativa da escolha do banco
- [x] Criar o `Dockerfile` da aplicação
- [x] Criar o `docker-compose.yml` com aplicação e banco
- [x] Criar o `.env.example` e garantir que nenhum segredo vai para o repositório
- [x] Configurar o Swagger/OpenAPI
- [x] Configurar o tratamento global de exceções e o padrão de erros da API
- [x] Configurar a ferramenta de cobertura (JaCoCo)
- [x] Montar o pipeline de CI (build + testes + cobertura)
- [x] Implementar os objetos de valor compartilhados: CPF/CNPJ, placa e dinheiro
- [x] Escrever os testes unitários dos objetos de valor

## Fase 3: Segurança e cadastros

- [x] Implementar o login e a emissão do JWT
- [x] Proteger as APIs administrativas com JWT
- [x] Criar o usuário administrador de demonstração e documentar o procedimento de autenticação
- [x] Implementar o CRUD de clientes com validação de CPF/CNPJ
- [x] Implementar o CRUD de veículos com validação de placa e vínculo ao cliente
- [x] Implementar o CRUD de serviços (catálogo)
- [x] Implementar o CRUD de peças e insumos
- [x] Documentar todos os endpoints no Swagger
- [x] Escrever os testes unitários e de integração dos cadastros

## Fase 4: Núcleo da Ordem de Serviço

- [x] Implementar o agregado OS com status inicial "Recebida"
- [x] Implementar a criação da OS identificando o cliente por CPF/CNPJ
- [x] Associar o veículo à OS (cadastrando-o se necessário)
- [x] Implementar a inclusão de serviços na OS
- [x] Implementar a inclusão de peças e insumos na OS
- [x] Implementar a geração automática do orçamento (serviços + peças)
- [x] Implementar o envio ou a disponibilização do orçamento ao cliente
- [x] Implementar o registro de aprovação ou rejeição do orçamento
- [x] Implementar a notificação ao cliente quando a OS for finalizada
- [x] Implementar a máquina de estados completa: Recebida → Em diagnóstico → Aguardando aprovação → Em execução → Finalizada → Entregue
- [x] Bloquear transições inválidas com erros claros
- [x] Fazer as alterações automáticas de status conforme as ações do sistema
- [x] Registrar o histórico de transições com timestamps
- [x] Implementar a listagem e o detalhamento de OS (admin)
- [x] Implementar a consulta de andamento pelo cliente via API
- [x] Garantir o tratamento transacional dos fluxos principais
- [x] Implementar os eventos de domínio da OS
- [x] Escrever os testes unitários do agregado (transições, orçamento, regras)

## Fase 5: Estoque e tempo médio

- [ ] Implementar o controle de estoque com movimentações
- [ ] Implementar a baixa de estoque conforme a regra definida na Fase 1
- [ ] Tratar a falta de estoque (bloqueio ou alerta)
- [ ] Garantir a consistência entre estoque e OS dentro da mesma transação
- [ ] Tratar a concorrência na baixa de estoque (ex.: duas OS usando a mesma peça)
- [ ] Implementar o cálculo do tempo médio de execução dos serviços
- [ ] Expor o endpoint de monitoramento do tempo médio
- [ ] Escrever os testes do estoque e do relatório

## Fase 6: Qualidade e vulnerabilidades

- [ ] Escrever os testes de integração dos fluxos principais (criação, orçamento, aprovação, mudança de status, consulta do cliente)
- [ ] Validar o uso de Testcontainers ou ambiente equivalente nos testes de integração
- [ ] Medir a cobertura e atingir no mínimo 80% nos domínios críticos
- [ ] Salvar a evidência de cobertura em `docs/coverage/`
- [ ] Rodar a análise de vulnerabilidades nas dependências
- [ ] Rodar a análise de vulnerabilidades na imagem Docker
- [ ] Corrigir as vulnerabilidades críticas e altas encontradas
- [ ] Salvar o relatório em `docs/security/`
- [ ] Revisar o código em busca de credenciais ou dados sensíveis no repositório e no histórico do Git

## Fase 7: Documentação e README

- [ ] Escrever o objetivo do projeto e a descrição resumida da solução
- [ ] Documentar a arquitetura em camadas (diagrama + explicação)
- [ ] Listar as tecnologias utilizadas
- [ ] Documentar os pré-requisitos e as instruções de execução
- [ ] Documentar a execução dos testes
- [ ] Documentar o acesso ao Swagger
- [ ] Documentar a decisão e a justificativa do banco de dados
- [ ] Documentar os usuários e credenciais de demonstração
- [ ] Descrever a estrutura dos principais diretórios
- [ ] Incluir o link da documentação DDD
- [ ] Completar `linguagem-ubiqua.md` com a tabela termo → classe no código
- [ ] Reservar o espaço do link do vídeo no README (preencher na Fase 8)
- [ ] Validar o README: clonar em máquina limpa e subir tudo só com `docker-compose up`

## Fase 8: Vídeo e PDF de entrega

- [ ] Escrever o roteiro cronometrado do vídeo (máximo de 15 minutos), cobrindo: proposta, arquitetura, organização do monólito e camadas, banco, Event Storming, elementos de DDD, fluxo completo da OS, serviços/peças/insumos, orçamento, status, autenticação JWT, execução, Swagger, testes e vulnerabilidades
- [ ] Ensaiar e gravar o vídeo com áudio claro e demonstração real
- [ ] Publicar no YouTube como **público**
- [ ] Congelar o código: criar a tag/release da versão final e anotar a branch e o hash do commit
- [ ] Conferir que o vídeo corresponde exatamente a esse commit
- [ ] Atualizar o README com o link do vídeo
- [ ] Montar o PDF: primeira página (curso SOAT, fase 1, nº do grupo, nome, RM, Discord, stack), links clicáveis do repositório, branch + hash, link do vídeo e link do DDD
- [ ] Testar todos os links em aba anônima (GitHub, YouTube, Miro)
- [ ] Enviar o PDF

## Buffer: Revisão final

- [ ] Passar o checklist completo do enunciado item por item
- [ ] Corrigir os pontos encontrados
- [ ] Reenviar o PDF, se necessário
- [ ] (Opcional, só se tudo acima estiver fechado) Tela simples em React para acompanhamento da OS pelo cliente
