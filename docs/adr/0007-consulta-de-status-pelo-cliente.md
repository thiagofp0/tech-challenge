# ADR-0007: Consulta de status pelo cliente com CPF/CNPJ e placa, sem JWT

- **Status:** Aceita
- **Data:** 2026-12-03
- **Decisores:** Thiago Ferreira (RM379140)
- **Relacionadas:** [ADR-0008](0008-jwt-nas-apis-administrativas.md)

## Contexto

O desafio pede uma API para o cliente acompanhar o status da sua OS. O cliente não
tem conta no sistema: ele só interage com a oficina pelo atendimento e pelos dois
e-mails que recebe (orçamento e serviço finalizado). O Event Storming não define
como o cliente se identifica nessa consulta.

## Opções consideradas

1. **Exigir JWT do cliente**: seguro, mas obriga a criar cadastro de usuário,
   senha e login para clientes, o que não existe no domínio.
2. **Consulta pelo id ou número da OS**: simples, mas ids sequenciais podem ser
   adivinhados e expõem OS de outras pessoas.
3. **Link com token enviado por e-mail**: bom para o cliente, mas depende do
   provedor de e-mail e de gestão de tokens.
4. **CPF/CNPJ + placa do veículo como credencial**: dados que o cliente já tem; o
   par só é válido se o veículo pertencer àquele cliente.

## Decisão

A consulta de status **não usa JWT**. O cliente informa **o seu documento (`documentType`
CPF ou CNPJ e `documentNumber`) e a `LicensePlate` do veículo**, e o par funciona como credencial:

- os dois valores passam pelas mesmas validações do cadastro;
- a consulta só tem sucesso se o veículo com aquela placa pertencer ao cliente com
  aquele CPF/CNPJ, e retorna as ordens de serviço desse veículo com o status atual;
- qualquer divergência (CPF/CNPJ desconhecido, placa desconhecida ou placa de outro
  cliente) recebe a **mesma resposta "não encontrado"**, para não revelar quais
  clientes ou placas existem;
- a consulta é somente leitura e pode ser feita em qualquer status.

## Consequências

- **Positivas:** o cliente consulta sem cadastro de usuário; não expõe OS de
  outros clientes por ids sequenciais; implementação simples.
- **Negativas / trade-offs:** CPF e placa não são segredos fortes (a placa é
  visível e o CPF circula em muitos lugares), então a proteção é limitada; o
  endpoint fica sujeito a tentativas de força bruta.
- **Ações decorrentes:** enviar os dados no corpo de um `POST` (e não na URL),
  para não registrar CPF em logs de acesso; não registrar CPF/CNPJ em logs da
  aplicação; avaliar limite de requisições (rate limiting) na fase de
  vulnerabilidades.

## Atualizações

- **Implementação (issue #37, 2026-12-22):** `POST /service-order-tracking`, com
  `documentType`, `documentNumber` e `licensePlate` no corpo. É um recurso próprio,
  fora de `/service-orders`, liberado sem JWT por uma cadeia de filtros que casa só com
  esse método e esse caminho (`ServiceOrderTrackingSecurityConfig`): as APIs
  administrativas continuam exigindo o token, e um `Authorization` vencido não atrapalha
  o cliente.
- **Quais OS:** só as do veículo **atendidas para aquele cliente** (o cliente da OS), das
  mais recentes para as mais antigas, sem paginação, porque um veículo tem poucas OS.
  Depois de uma transferência do veículo, o novo dono não vê as OS do dono anterior, e o
  dono anterior, que não é mais dono do veículo, recebe o mesmo "não encontrado". Um
  veículo do cliente sem OS devolve uma lista vazia.
- **O que a resposta traz:** o status atual e a descrição em português, as datas de cada
  etapa, o orçamento com a decisão do cliente e o histórico de status (de, para e quando).
  Ficam de fora os dados internos da oficina: ids do mecânico e de quem executou cada
  transição, relato e linhas da OS.
- **Erros:** documento ou placa com formato inválido recebem o erro de validação do
  cadastro (422), porque esse erro não revela se o cliente ou a placa existem; campo
  faltando recebe 400.
- **Pendente:** o limite de requisições (rate limiting) continua para a fase de
  vulnerabilidades.

## Referências

- [CLAUDE.md](../../CLAUDE.md), fluxo 2 "Service order tracking".
- [Fase 1 - Tech Challenge](../ddd/Fase%201%20-%20Tech%20Challenge.pdf): API de acompanhamento da OS.
