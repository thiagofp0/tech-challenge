# Dicionário de Linguagem Ubíqua

## Entidades e Agregados

- **Cliente:** Pessoa física ou jurídica que solicita um serviço e é identificada por um documento (CPF/CNPJ). É quem recebe notificações e aprova ou recusa orçamentos. O cadastro tem nome (ou razão social), documento, e-mail e telefone, todos obrigatórios.
- **Veículo:** Bem pertencente ao cliente sobre o qual o serviço é realizado. É identificado por um código único (placa) e vinculado a um cliente, o dono. O cadastro tem placa, marca, modelo e ano do modelo, todos obrigatórios. Em outro setor, seria o "ativo" ou "equipamento".
- **Ordem de Serviço (OS):** Registro central que acompanha todo o ciclo de um atendimento, do recebimento à entrega. Reúne serviços, peças, orçamento e status.
- **Peça/Insumo:** Item material cadastrado e controlado em estoque, que pode ser consumido na execução de uma OS.
- **Serviço do Catálogo:** Trabalho que a oficina oferece (ex.: troca de óleo, alinhamento), com nome, descrição e preço de tabela. É adicionado à OS como serviço solicitado ou não solicitado; a OS guarda o nome e o preço daquele momento. Pode estar ativo ou inativo.
- **Funcionário:** Pessoa da oficina com acesso ao sistema (Atendente, Mecânico ou Administrador), identificada por um login e uma senha, com um papel que define o que pode fazer. Um funcionário inativo não consegue entrar no sistema. O cliente não é funcionário e não faz login.

## Atores

- **Cliente:** Quem solicita o serviço, consulta o andamento e decide sobre o orçamento.
- **Atendente:** Profissional que recebe o cliente, faz os cadastros, abre a OS e conduz a entrega ao final.
- **Mecânico:** Profissional técnico que realiza o diagnóstico e executa o serviço. Em outro setor, seria o "técnico" ou "executor".
- **Administrador:** Responsável pela gestão do cadastro e do estoque de peças/insumos.

## Sistemas Externos

- **Provedor de Serviço de E-mail:** Serviço de terceiros usado para enviar notificações e receber as respostas do cliente.

## Identificação e Cadastro

- **Cadastro de Cliente:** Processo de registrar um novo cliente. Começa com o início do cadastro e a validação do documento, e termina com o cliente cadastrado.
- **Cadastro de Veículo:** Processo de registrar um bem vinculado a um cliente, com validação do identificador único.
- **Ano do Modelo:** Ano do modelo do veículo, entre 1900 e o ano seguinte ao atual (as montadoras lançam o modelo do ano seguinte antes da virada).
- **Transferência de Veículo:** Mudança do dono do veículo para outro cliente já cadastrado, quando o bem é vendido. As OS já abertas continuam com o cliente que foi atendido nelas; a consulta de status passa a valer só para o novo dono.
- **Documento do Cliente:** CPF (pessoa física) ou CNPJ (pessoa jurídica) que identifica o cliente. É guardado sem pontos, barra ou traço; o CNPJ pode ser alfanumérico (formato vigente a partir de 2026).
- **E-mail do Cliente:** Endereço que recebe o orçamento e o aviso de serviço finalizado. Obrigatório, com o formato `nome@dominio.tld` e até 254 caracteres; o domínio é guardado em minúsculas.
- **Telefone do Cliente:** Contato do cliente, obrigatório e guardado só com os dígitos: DDD e número, fixo ou celular, com ou sem o código do país 55. Não é usado nas notificações.
- **Placa:** Identificador único do veículo no sistema todo (não só entre os veículos do cliente), no padrão antigo (ABC1234) ou Mercosul (ABC1D23), guardado em maiúsculas e sem hífen. Pode ser alterada, por exemplo na conversão para o padrão Mercosul.
- **Validação de CPF/CNPJ:** Verificação de que o documento informado é válido (tamanho e dígitos verificadores) antes de concluir o cadastro do cliente.
- **Validação de Placa:** Verificação de que o identificador do veículo segue o padrão antigo ou o Mercosul antes de concluir o cadastro.
- **Identificação de Cliente:** Busca de um cliente já existente no sistema pelo documento (CPF/CNPJ), validado com as mesmas regras do cadastro. O resultado é "cliente identificado" ou "não identificado", e este último leva ao cadastro.
- **Identificação de Veículo:** Busca do bem na lista de veículos do cliente. O resultado é "veículo identificado" ou "não identificado", e este último leva ao cadastro.
- **Autenticação do Cliente:** Confirmação da identidade do cliente para consultar suas OS. O cliente informa o CPF/CNPJ e a placa do veículo, e esse par serve como credencial. Não usa JWT, que é exigido apenas nas APIs administrativas.
- **Autenticação do Funcionário:** Login do funcionário com usuário e senha, que emite o token de acesso (JWT) exigido nas APIs administrativas. O token leva o papel do funcionário. Usuário inexistente, senha errada e funcionário inativo recebem a mesma resposta, para não revelar quais logins existem.

## Atendimento e Ordem de Serviço

- **Atendimento:** Interação entre cliente e empresa que origina uma OS. Tem início e fim explícitos.
- **Inicialização da OS:** Abertura formal de uma ordem de serviço, que passa ao status "Recebida". Feita pelo atendente com o documento (CPF/CNPJ) do cliente e a placa do veículo, depois de os dois serem identificados: se o cliente ou o veículo não estiver cadastrado, o cadastro é feito antes. O veículo precisa ser do cliente (se mudou de dono, faz-se antes a transferência). Pode trazer o relato do cliente (observações).
- **OS em Aberto:** OS que ainda não foi entregue (qualquer status antes de "Entregue"). Um veículo tem no máximo uma OS em aberto.
- **Serviço Solicitado:** Serviço pedido explicitamente pelo cliente e adicionado à OS.
- **Serviço Não Solicitado:** Serviço identificado pela empresa como necessário, mas não pedido pelo cliente. É adicionado à OS e passa pelo mesmo processo de aprovação.
- **Adição de Peça à OS:** Inclusão de um item de estoque na OS como componente previsto do serviço. Feita pelo mecânico até o fim do diagnóstico (a primeira inclusão numa OS recebida inicia o diagnóstico, ADR-0022), gera uma **reserva** do item e não baixa o estoque. Se o item já está na OS, a quantidade nova soma à reserva existente (**Reserva Somada**), e a linha mantém o nome e o preço da primeira reserva.
- **Serviço na OS:** Serviço do catálogo incluído na OS (solicitado ou não solicitado), com a quantidade e uma cópia do nome e do preço do momento em que foi adicionado. Um mesmo serviço do catálogo aparece no máximo uma vez em cada OS.
- **Peça/Insumo na OS:** Item de estoque incluído na OS, com a quantidade reservada e uma cópia do nome e do preço do momento da reserva. Um mesmo item aparece no máximo uma vez em cada OS. Sua situação é *reservada* (aguarda a decisão de uso), *utilizada* (com a quantidade de fato usada, no máximo a reservada) ou *liberada* (reserva abdicada).
- **Status da OS:** Estado atual da OS no fluxo. Os estados identificados são: Recebida, Em Diagnóstico, Aguardando Aprovação, Em Execução, Finalizada e Entregue. Uma OS recebida ainda não tem mecânico, serviços, peças nem orçamento.
- **Ação na OS:** Comando de um funcionário que move a OS pela máquina de estados: adicionar serviço solicitado, adicionar serviço não solicitado, adicionar peça/insumo, finalizar o diagnóstico, iniciar a execução, finalizar a execução e entregar o veículo. Cada ação só parte de certos status: as inclusões, de "Recebida" ou "Em Diagnóstico"; o fim do diagnóstico, de "Em Diagnóstico"; o início da execução, de "Aguardando Aprovação" com o orçamento aprovado; o fim da execução, de "Em Execução"; a entrega, de "Finalizada". A decisão do orçamento pelo cliente não entra aqui: depende da situação do orçamento.
- **Status Resultante da Ação:** Status a que uma ação na OS leva, pela política que reage ao evento dela no Event Storming: as inclusões levam a "Em Diagnóstico" (a primeira, numa OS recebida, inicia o diagnóstico; nas outras o status não muda); o fim do diagnóstico, a "Aguardando Aprovação"; o início da execução, a "Em Execução"; o fim da execução, a "Finalizada"; a entrega, a "Entregue". Ninguém informa o status: ele sempre resulta da ação (ADR-0006). Na decisão do orçamento, o resultado depende da decisão: a aprovação mantém "Aguardando Aprovação" e a reprovação leva a "Finalizada" (ADR-0027).
- **Transição Inválida:** Tentativa de uma ação na OS a partir de um status de onde ela não pode partir. É recusada sem mudar nada, com uma mensagem que diz a ação tentada, o status atual e o que falta (ou o que já aconteceu), ex.: "Não é possível finalizar o diagnóstico: a OS está com status "Recebida". O diagnóstico ainda não foi iniciado: adicione um serviço ou uma peça antes."
- **Marcos da OS:** Datas registradas ao longo do fluxo: abertura, início e fim do diagnóstico, início e fim da execução, finalização e entrega. Cada uma só existe a partir do status em que é registrada, e elas seguem a ordem do fluxo. Uma OS com orçamento reprovado não tem datas de execução.
- **Transição de Status:** Registro de uma mudança de status da OS: o status anterior (nenhum, na abertura), o status novo, a data e hora e quem executou o comando. Quem executa é o funcionário do comando (o atendente que abriu a OS, o mecânico que adicionou o primeiro item, quem finalizou o diagnóstico, e assim por diante); só a finalização pela reprovação do orçamento não tem funcionário, porque vem do cliente pelo link do e-mail (ADR-0027). A data da transição é a do marco do status alcançado.
- **Histórico de Status da OS:** Sequência das transições de status da OS, na ordem do fluxo, com uma transição para cada status alcançado. Serve de auditoria (quem fez o quê e quando) e para os cálculos de tempo, como o tempo médio de execução. Só cresce: uma transição registrada não muda nem sai do histórico, e uma ação que não muda o status (uma inclusão numa OS já em diagnóstico, a aprovação do orçamento) não gera transição (ADR-0030).
- **Consulta de Status:** Solicitação (via API) do estado atual da OS, feita pelo cliente com CPF/CNPJ e placa do veículo. Retorna as OS daquele veículo atendidas para aquele cliente, das mais recentes para as mais antigas, com o status vigente de cada uma.

## Diagnóstico

- **Designação de Mecânico:** Atribuição de um profissional responsável pela avaliação técnica. Quem adiciona o primeiro item a uma OS recebida passa a ser o mecânico responsável por ela (ADR-0022).
- **Diagnóstico:** Avaliação técnica que identifica o que precisa ser feito. Tem início e fim registrados no sistema. Começa com a inclusão do primeiro item (serviço ou peça) na OS, sem um comando próprio (ADR-0022).
- **Fim do Diagnóstico:** Comando "Finaliza o diagnóstico no sistema", dado por qualquer funcionário numa OS "Em Diagnóstico". Registra a data do fim do diagnóstico, gera o orçamento e coloca a OS em "Aguardando Aprovação", tudo num só passo. Numa OS "Recebida" o diagnóstico ainda não começou, e depois dele já terminou: nos dois casos o comando é recusado.
- **Identificação de Peça:** Reconhecimento, durante o diagnóstico, dos itens necessários para o serviço.

## Orçamento

- **Valor Monetário (Dinheiro):** Quantia numa moeda (real por padrão), nunca negativa, com 3 casas decimais e arredondamento bancário. Valores em moedas diferentes não são somados nem subtraídos.
- **Orçamento:** Estimativa de serviços e peças a ser aprovada pelo cliente antes da execução. É gerado automaticamente ao fim do diagnóstico. Tem o total dos serviços (preço × quantidade de cada um), o total das peças/insumos (preço × quantidade reservada) e o valor total, a soma dos dois. O total de cada linha é arredondado a 3 casas (arredondamento bancário) e os totais somam as linhas já arredondadas, os mesmos valores que o cliente vê em cada linha. Cada OS tem no máximo um orçamento.
- **Preço Congelado:** Preço que cada serviço ou peça/insumo tinha quando entrou na OS, guardado na própria linha da OS. É o preço usado no orçamento, mesmo que o preço de tabela do catálogo ou o do estoque mude durante o diagnóstico (ADR-0025).
- **Situação do Orçamento:** Pendente (aguardando a decisão do cliente), aprovado ou reprovado. A data da decisão é registrada quando o cliente aprova ou reprova.
- **Decisão do Orçamento:** Comando "Avalia o orçamento da OS e responde o email com a decisão": o cliente abre o link de decisão, confere o resumo e confirma a aprovação ou a reprovação. Só um orçamento pendente pode ser decidido; depois, o mesmo link só mostra o que foi decidido (ADR-0027).
- **Aprovação do Orçamento:** Decisão do cliente que autoriza a execução do serviço. A OS continua "Aguardando Aprovação", com as peças/insumos reservados, até o mecânico iniciar a execução.
- **Reprovação do Orçamento:** Decisão do cliente que recusa o orçamento e impede a execução. No mesmo passo, todas as reservas de peças/insumos da OS são liberadas e a OS vai direto para "Finalizada", sem o passo do atendente do board (ADR-0027).
- **Resposta por E-mail:** Canal pelo qual o cliente confirma ou recusa o orçamento. Na fase 1, o cliente responde pelos links de decisão do e-mail do orçamento (ADR-0010).
- **Notificação do Orçamento:** E-mail enviado ao cliente logo depois do fim do diagnóstico, com o veículo, os serviços solicitados, os não solicitados, as peças/insumos, os totais e os links de decisão. É enviado depois de a OS ser gravada: se o envio falhar, o diagnóstico continua finalizado (ADR-0026).
- **Token de Decisão:** Código secreto e de uso único, gerado para cada notificação do orçamento, que identifica a OS nos links de decisão. O sistema guarda só o hash dele. Decide o orçamento uma única vez, enquanto ele estiver pendente; depois, o link só mostra a decisão (ADR-0027).
- **Link de Decisão:** Endereço no e-mail do orçamento para aprovar ou reprovar, com o token de decisão. Abrir o link só mostra o resumo e pede a confirmação; a decisão é registrada quando o cliente confirma (ADR-0026).

## Execução e Entrega

- **Execução do Serviço:** Realização do trabalho pelo profissional. Tem início e fim registrados no sistema, que alimentam o tempo médio de execução.
- **Tempo Médio de Execução:** Média, por OS (e não por serviço do catálogo), do tempo corrido entre o início e o fim da execução, incluindo noites e fins de semana. Entram as OS cuja execução terminou no período consultado, já entregues ou não; as com orçamento reprovado não foram executadas e ficam de fora. Vem sempre com a quantidade de OS; sem nenhuma OS no período, não há média.
- **Período:** Intervalo de dias de uma consulta, no fuso da oficina (America/Sao_Paulo), com a data inicial e a final incluídas. Cada data é opcional: sem ela, o período fica aberto daquele lado. A inicial não pode ser depois da final.
- **Início da Execução:** Comando "Inicia serviço no sistema", dado por qualquer funcionário numa OS "Aguardando Aprovação" com o orçamento aprovado pelo cliente. Registra o início da execução e coloca a OS "Em Execução". Antes da aprovação, ou depois de a execução começar, o comando é recusado. As peças/insumos continuam reservados.
- **Finalização do Serviço:** Comando "Finaliza o serviço no veículo", dado por qualquer funcionário numa OS "Em Execução". Registra o fim da execução, que é também a finalização, muda o status da OS para "Finalizada" e dispara a notificação ao cliente. As peças/insumos que continuam reservados não foram usados: as reservas são liberadas no estoque, na mesma transação (ADR-0028).
- **Liberação para Entrega:** Fim do atendimento, quando o bem está pronto para ser retirado.
- **Entrega:** Comando "Sinaliza que veículo foi entregue no sistema": o atendente registra a retirada do bem pelo cliente numa OS "Finalizada" (pelo serviço concluído ou pelo orçamento reprovado). Registra a data da entrega e move a OS para "Entregue", o status final; a partir daí o veículo pode ter uma OS nova.

## Notificações

- **Notificação:** Comunicação enviada ao cliente sobre marcos relevantes. Os marcos são: orçamento gerado e OS finalizada (com o serviço concluído ou após a reprovação do orçamento).
- **Notificação por E-mail:** Notificação enviada pelo provedor de e-mail, com orçamento para aprovação ou aviso de conclusão.
- **Notificação de OS Finalizada:** E-mail enviado ao cliente quando a OS chega a "Finalizada", com o número da OS e o veículo (marca, modelo e placa), avisando que o veículo pode ser retirado. Se o orçamento foi reprovado, diz que o serviço não foi executado. Como a notificação do orçamento, sai depois de a OS ser gravada: se o envio falhar, a OS continua finalizada (ADR-0026). É enviada nos dois caminhos até "Finalizada": a reprovação do orçamento e o fim da execução.

## Estoque

- **Estoque:** Quantidade disponível de cada peça/insumo.
- **Tipo de Item:** Peça (componente, ex.: filtro de óleo) ou insumo (material consumido, ex.: óleo, fluido de freio).
- **Unidade de Medida:** Unidade em que o item é controlado: unidade, litro, quilograma ou metro. Vale para todas as quantidades do item e para o preço unitário (ex.: preço por litro).
- **Quantidade em Mãos:** O que existe fisicamente do item. Aumenta com a entrada de estoque e diminui com a utilização.
- **Quantidade Reservada:** O que está comprometido com OS em andamento. Aumenta com a reserva e diminui com a utilização ou a abdicação da reserva.
- **Quantidade Disponível:** Quantidade em mãos menos a reservada: o que ainda pode ser reservado. É calculada, não registrada.
- **Falta de Estoque:** Situação em que a quantidade pedida para a OS é maior que a disponível do item. A reserva é recusada por inteiro (não há reserva parcial). Não há estoque mínimo nem alerta de estoque baixo na fase 1 (ADR-0009).
- **Cadastro de Peça/Insumo:** Registro de um novo item no catálogo, com nome, tipo, unidade de medida e preço unitário. O item nasce sem estoque e pode ser editado, visualizado ou excluído.
- **Entrada de Estoque:** Acréscimo de unidades de um item já cadastrado, aumentando a quantidade em mãos.
- **Baixa de Estoque:** Redução automática da quantidade em mãos quando o item é usado em uma OS, na quantidade de fato usada. O estoque guarda só as quantidades atuais, sem histórico de movimentações (ADR-0009).
- **Reserva de Peça:** Separação de um item para uma OS, que acontece quando a peça é adicionada à OS. O saldo em estoque ainda não é reduzido.
- **Abdicação de Reserva:** Liberação de uma peça antes reservada e não utilizada na OS, que devolve o item à disponibilidade sem mudar a quantidade em mãos. Acontece pelo comando "Não utiliza peça/insumo na OS", dado por qualquer funcionário numa OS "Em Execução", e também na reprovação do orçamento, no fim da execução e na sobra de um uso menor que o reservado.
- **Utilização de Peça:** Consumo efetivo de um item reservado em uma OS. É o que dispara a baixa de estoque. Comando "Utiliza peça/insumo na OS", dado por qualquer funcionário numa OS "Em Execução", com a quantidade de fato usada (maior que zero e no máximo a reservada). Não muda o status da OS nem o orçamento aprovado.

## Catálogo de Serviços

- **Catálogo de Serviços:** Conjunto dos serviços que a oficina oferece, mantido pelos funcionários. Não aparece no Event Storming: é um requisito do enunciado.
- **Cadastro de Serviço:** Registro de um novo serviço no catálogo, com nome, descrição e preço de tabela. O serviço nasce ativo e pode ser editado, visualizado, excluído ou inativado.
- **Preço de Tabela:** Preço atual do serviço no catálogo. Alterá-lo vale só para as próximas OS: as que já têm o serviço guardam o preço do momento em que ele foi adicionado.
- **Inativação de Serviço:** Retirada de um serviço do catálogo ativo sem apagá-lo. O serviço inativo continua nas OS que já o têm, mas não pode ser adicionado a novas OS. Acontece quando se pede a exclusão de um serviço que já aparece em alguma OS.
- **Reativação de Serviço:** Volta de um serviço inativo ao catálogo ativo, quando ele pode de novo ser adicionado a novas OS.

## Eventos e Políticas

- **Evento de Domínio:** Fato de negócio que já aconteceu numa OS, com nome no passado, como no Event Storming ("EV"): OS iniciada, serviço solicitado ou não solicitado adicionado, peça reservada, peça utilizada, estoque diminuído, reserva liberada, diagnóstico finalizado, orçamento gerado, orçamento aprovado ou reprovado, serviço iniciado, serviço finalizado, veículo entregue e status da OS alterado (uma por transição do histórico). Cada comando da OS publica os seus eventos depois de gravado; um comando que falhou não publica nada (ADR-0031).
- **Política:** Regra que reage a um evento ("POL" no Event Storming). As mudanças de status, o orçamento e as reservas acontecem no próprio comando, na mesma transação (ADR-0006); as notificações ao cliente reagem aos eventos depois da gravação: "Orçamento gerado" envia o orçamento e "Status da OS alterado para Finalizada" envia o aviso de OS finalizada. Uma política não cumprida (o e-mail que não saiu) não desfaz o comando.

## Políticas (Regras de Negócio)

- **Início da OS → Status "Recebida":** Ao abrir a OS, o status passa automaticamente para "Recebida".
- **Inclusão do Primeiro Item → Início do Diagnóstico e Status "Em Diagnóstico":** Quando o primeiro item (serviço solicitado, serviço não solicitado ou peça) é adicionado a uma OS "Recebida", o diagnóstico é iniciado: o status passa para "Em Diagnóstico", quem adicionou o item passa a ser o mecânico responsável e o momento da inclusão é o início do diagnóstico. Substitui o comando "Inicia o diagnóstico no sistema" do board (ADR-0022).
- **Fim do Diagnóstico → "Aguardando Aprovação" e Geração do Orçamento:** Encerrar o diagnóstico gera o orçamento pendente, com o preço congelado de cada item, e coloca a OS em espera pela decisão do cliente. A mudança de status e o orçamento são gravados juntos, na mesma transação.
- **Orçamento Gerado → Notificação ao Cliente:** O cliente é avisado por e-mail e solicitado a aprovar. O e-mail sai depois da gravação do fim do diagnóstico e traz os links de decisão; uma falha no envio não desfaz o diagnóstico (ADR-0026).
- **Início do Serviço → Status "Em Execução":** Iniciar a execução de uma OS com o orçamento aprovado atualiza o status e registra o início da execução.
- **Fim do Serviço → Liberação das Reservas Não Utilizadas, Status "Finalizada" e Notificação:** Concluir o serviço registra o fim da execução e coloca a OS em "Finalizada"; as peças/insumos ainda reservados são liberados no estoque na mesma transação (ADR-0028). Depois da gravação, o cliente é avisado por e-mail.
- **OS Finalizada → Nenhuma Reserva Pendente:** Uma OS finalizada ou entregue não tem peças/insumos reservados: cada um foi utilizado ou liberado (ADR-0028).
- **Orçamento Reprovado → Liberação das Reservas e Status "Finalizada":** Com a recusa, nada é executado: as reservas da OS são liberadas no estoque e a OS passa direto para "Finalizada", tudo na mesma transação (ADR-0009, ADR-0027).
- **OS Finalizada → Notificação ao Cliente:** Em qualquer caminho (serviço concluído ou orçamento reprovado), o cliente é avisado por e-mail de que o veículo pode ser retirado. O e-mail sai depois da gravação da OS finalizada; uma falha no envio não desfaz a finalização (ADR-0026).
- **Retirada do Bem → Status "Entregue":** Quando o cliente retira o bem, o atendente sinaliza a entrega no sistema e a OS passa para "Entregue".
- **Adição de Peça à OS → Reserva:** Adicionar uma peça à OS reserva o item, sem reduzir o saldo. A linha na OS e a reserva no estoque são gravadas juntas, na mesma transação (ADR-0024).
- **Reserva Somente com Disponível:** A reserva só é feita se a quantidade disponível do item (em mãos − reservada) for suficiente; senão, há falta de estoque: nada é reservado, a OS não muda e o mecânico é informado do item, da quantidade solicitada e da disponível. Itens controlados por unidade só são reservados em quantidades inteiras.
- **Uso de Peça → Baixa de Estoque:** Consumir um item em uma OS diminui a quantidade em mãos no que foi usado e encerra a reserva inteira do item naquela OS: a sobra volta ao disponível. A OS e o estoque são gravados juntos, na mesma transação (ADR-0009, ADR-0024).
- **Peça Não Utilizada → Abdicação da Reserva:** Uma peça reservada e não usada volta à disponibilidade, na mesma transação que muda a OS.
- **Decisão de Uso Única:** Cada peça/insumo da OS é utilizada ou tem a reserva liberada uma única vez, e só durante a execução.
- **Nome de Peça/Insumo Único:** Dois itens não podem ter o mesmo nome, mesmo com maiúsculas diferentes.
- **Itens por Unidade Só em Quantidades Inteiras:** Um item controlado por unidade não aceita quantidades fracionadas (não existe 1,5 filtro de óleo). Litro, quilograma e metro aceitam até 3 casas decimais.
- **Unidade de Medida Travada com Saldo:** A unidade de medida de um item só muda quando ele não tem quantidade em mãos nem reservada; senão o saldo perderia o sentido (10 litros virariam 10 quilos).
- **Exclusão de Peça/Insumo Somente sem Reserva e sem OS:** Um item com quantidade reservada, ou que aparece em alguma OS, não pode ser excluído.
- **Documento de Cliente Único:** Dois clientes não podem ter o mesmo documento (tipo e número). Vale no cadastro e na alteração dos dados: o documento pode ser corrigido, desde que não seja de outro cliente.
- **Exclusão de Cliente Somente sem OS e sem Veículos:** Um cliente que aparece em alguma OS não pode ser excluído, porque a OS guarda quem foi atendido. Um cliente com veículos cadastrados também não: os veículos precisam ser excluídos antes.
- **Placa Única:** Dois veículos não podem ter a mesma placa, mesmo de clientes diferentes. Vale no cadastro e na alteração dos dados: a placa pode ser corrigida, desde que não seja de outro veículo. Um veículo que muda de dono é transferido, não cadastrado de novo.
- **Transferência Somente para Outro Cliente Cadastrado:** O novo dono precisa existir e ser diferente do dono atual.
- **Exclusão de Veículo Somente sem OS:** Um veículo que aparece em alguma OS não pode ser excluído, porque a OS guarda em qual veículo o serviço foi feito.
- **Nome de Serviço Único:** Dois serviços do catálogo não podem ter o mesmo nome, mesmo com maiúsculas diferentes, estejam ativos ou inativos.
- **Exclusão de Serviço Usado em OS → Inativação:** Um serviço que nunca foi usado em OS é excluído. Um que já aparece em alguma OS não é apagado, porque as OS continuam apontando para ele: pedir a exclusão o inativa.
- **Serviço Inativo Não Entra em Novas OS:** Só serviços ativos podem ser adicionados a uma OS. As OS que já têm um serviço inativado não mudam.
- **OS Aberta Somente com Cliente e Veículo Identificados:** A OS só é iniciada depois que o cliente é identificado (ou cadastrado) pelo CPF/CNPJ e o veículo é identificado (ou cadastrado) na lista de veículos desse cliente.
- **Itens da OS Somente até o Fim do Diagnóstico:** Serviços solicitados, serviços não solicitados e peças são adicionados à OS pelo mecânico enquanto ela está "Recebida" (o primeiro item inicia o diagnóstico) ou "Em Diagnóstico". Depois do fim do diagnóstico o orçamento já foi gerado com os itens da OS, e nenhum item entra mais.
- **Validação de Documento e Identificador:** CPF/CNPJ e placa são validados antes de concluir os cadastros.
- **Consulta de Status:** Uma requisição de consulta retorna o status atual da OS.
- **Consulta de Status Somente com CPF/CNPJ e Placa Correspondentes:** O cliente informa o CPF/CNPJ e a placa do veículo, ambos validados com as mesmas regras do cadastro. A consulta só é atendida se a placa pertencer a um veículo daquele cliente. Qualquer divergência (documento inexistente, placa inexistente ou placa de outro cliente) recebe a mesma resposta de "não encontrado", para não revelar quais clientes ou placas estão cadastrados. Só aparecem as OS atendidas para aquele cliente: depois de uma transferência do veículo, o novo dono não vê as OS do dono anterior, e o dono anterior, que já não é dono do veículo, não consegue mais consultar.

## Modelos de Leitura (Visões de Consulta)

- **Listagem de Clientes:** Visão geral dos clientes cadastrados, ordenada pelo nome, com filtros opcionais por trecho do nome e pelo documento exato (CPF/CNPJ). É onde o atendente identifica o cliente.
- **Veículos do Cliente:** Visão dos bens vinculados a um cliente, ordenada pela placa, com filtro opcional pela placa exata. É onde o atendente identifica o veículo: se a placa não está entre os veículos do cliente, o veículo não é identificado e é cadastrado (ou, se for de outro cliente, transferido).
- **Listagem de OS:** Visão administrativa das ordens de serviço, das mais antigas para as mais recentes, com filtros opcionais e combináveis por um ou mais status, pelo cliente e pelo veículo. Filtro não informado (ou em branco) é desconsiderado; sem nenhum filtro, a listagem traz todas as OS, paginadas. Cada OS aparece resumida: status, cliente (com o nome), placa do veículo, mecânico, data de abertura e total do orçamento, quando já houver.
- **Listagem de OS Recebidas:** A Listagem de OS filtrada pelo status Recebida. É a fila de trabalho de onde o mecânico escolhe a OS para iniciar o diagnóstico, começando pela que chegou primeiro.
- **Detalhe da OS:** Visão completa de uma OS: serviços solicitados e não solicitados, peças/insumos, orçamento e histórico de status.
- **Tempo Médio de Execução das OS:** Visão administrativa do tempo médio de execução e da quantidade de OS executadas num período.
- **Listagem de Peças Cadastradas:** Visão do catálogo e do saldo de estoque, ordenada pelo nome, com filtros opcionais por tipo e por trecho do nome.
- **Detalhes do Item:** Visão detalhada de uma peça/insumo.
- **Listagem do Catálogo de Serviços:** Visão dos serviços do catálogo, ordenada pelo nome, com filtros opcionais por trecho do nome e por situação (ativos ou inativos).
- **Status das OS do Veículo:** Visão do cliente, obtida com CPF/CNPJ e placa, com as OS daquele veículo atendidas para aquele cliente, das mais recentes para as mais antigas: o status atual (com a descrição), as datas de cada etapa, o orçamento com a decisão e o histórico de status, sem dados internos da oficina (funcionários, relato, linhas da OS).

