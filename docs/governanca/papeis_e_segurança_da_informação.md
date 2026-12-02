# Papéis e Segurança da Informação

## 1. Papéis e responsabilidades

Considerando a utilização do sistema de previsão de inadimplência de cartão de crédito em uma instituição financeira, são definidos os responsáveis pelas atividades de gestão, qualidade, armazenamento e tratamento dos dados.

### Data Owner (Dono dos Dados)

**Responsável:** Gerente da área de Crédito.

**Responsabilidades:** define a finalidade do uso dos dados, autoriza os acessos às informações, estabelece as regras de utilização e garante que os dados sejam utilizados de acordo com os objetivos da instituição. Também aprova decisões relacionadas ao uso dos dados no processo de análise de risco de inadimplência.

### Data Steward (Gestor dos Dados)

**Responsável:** Analista de Governança de Dados ou Analista de Qualidade de Dados.

**Responsabilidades:** acompanha a qualidade dos dados, mantém o dicionário de dados atualizado, verifica o cumprimento das regras de validação, documenta alterações realizadas na base e garante que as informações utilizadas pelo modelo sejam consistentes e adequadas.

### Data Custodian (Custodiante dos Dados)

**Responsável:** Equipe de Tecnologia da Informação (TI), especialmente o administrador de banco de dados.

**Responsabilidades:** administra os bancos de dados, configura permissões de acesso, realiza backups, mantém a infraestrutura e aplica os mecanismos técnicos de segurança necessários para proteger as informações.

### Agentes de tratamento segundo a LGPD

Para a utilização do sistema em uma instituição financeira, os agentes de tratamento são definidos da seguinte maneira:

**Controlador**

**Responsável:** Instituição financeira.

**Responsabilidades:** decide a finalidade e os meios do tratamento dos dados dos clientes, determina como as informações são utilizadas e garante que o tratamento esteja de acordo com a LGPD.

**Operador**

**Responsável:** Empresa contratada para desenvolver, hospedar ou manter o sistema, quando realiza o tratamento de dados em nome da instituição financeira.

**Responsabilidades:** executa o tratamento dos dados conforme as instruções do controlador, aplica medidas de segurança e utiliza as informações somente para as finalidades autorizadas.

**Encarregado (DPO)**

**Responsável:** Profissional indicado pela instituição financeira para atuar como encarregado de proteção de dados.

**Responsabilidades:** atua como canal de comunicação entre a instituição, os titulares dos dados e a Autoridade Nacional de Proteção de Dados (ANPD), além de orientar os funcionários sobre as práticas de proteção de dados pessoais.

Essas responsabilidades são formalizadas pela instituição antes da utilização do sistema. Uma mesma organização pode acumular diferentes funções, desde que as responsabilidades estejam claramente definidas.

## 2. Segurança e controle de acesso

A segurança do sistema garante que os dados utilizados na previsão de inadimplência sejam acessados somente por pessoas autorizadas. Para isso, são estabelecidas permissões de acordo com as funções dos usuários, seguindo o princípio do menor privilégio.

O pré-processamento do modelo contempla a remoção dos identificadores `ID` e `SEX`, além da transformação da variável `AGE` em faixas etárias. Essas medidas reduzem a exposição de informações pessoais durante o processamento, mas não garantem, isoladamente, o anonimato dos dados.

### 2.1 Matriz de papéis e recursos

A matriz apresenta as permissões de cada perfil de usuário no sistema.

| Papel | Realizar predições | Consultar histórico | Acessar documentação do modelo |
|---|---|---|---|
| Analista de crédito | Sim | Sim, conforme autorização | Sim |
| Gestor de crédito | Sim | Sim, com acesso ampliado | Sim |
| Administrador de TI | Não, por padrão | Não, por padrão | Sim, documentação técnica |
| Data Steward | Sim, para validação autorizada | Sim, para auditoria da qualidade | Sim |
| Encarregado (DPO) | Não | Sim, quando necessário para auditoria ou atendimento de solicitações | Sim |

O acesso ao histórico é restrito aos usuários autorizados, pois contém informações pessoais e resultados das análises realizadas. As permissões são aplicadas conforme as atividades de cada usuário, evitando consultas e operações desnecessárias.

### 2.2 Criptografia

O sistema utiliza criptografia para proteger os dados durante a transmissão e o armazenamento.

Na comunicação entre o usuário e o sistema, é utilizado HTTPS com TLS, evitando que informações sejam interceptadas durante a transmissão.

Os dados armazenados no banco de dados e nos backups também recebem proteção por criptografia em repouso. As chaves de criptografia são protegidas e possuem acesso restrito.

### 2.3 Registro de acessos

O sistema mantém registros de acesso (logs) para acompanhar as atividades realizadas pelos usuários.

São registrados:

- Tentativas de login e autenticação.
- Realização de predições.
- Consultas ao histórico de resultados.
- Alterações nas informações armazenadas.
- Acessos administrativos.

Os registros contêm a identificação do usuário, a data, o horário e o tipo de operação realizada. Essas informações permitem investigar atividades suspeitas e realizar auditorias.

Os logs não armazenam senhas ou informações pessoais desnecessárias.

### 2.4 Prevenção de vazamento de dados (DLP)

O sistema adota medidas de prevenção contra vazamentos de informações, utilizando práticas de DLP (Data Loss Prevention).

Entre as medidas utilizadas estão:

- Restrição de downloads e exportações de dados a usuários autorizados.
- Impedimento do compartilhamento não autorizado de arquivos.
- Limitação do acesso às informações que possam identificar clientes.
- Utilização de dados anonimizados ou minimizados em relatórios sempre que possível.
- Monitoramento de tentativas de envio ou transferência indevida de informações.

Essas medidas ajudam a identificar e reduzir os riscos de exposição e compartilhamento indevido de dados.

### 2.5 Autenticação e autorização

O sistema utiliza autenticação individual para identificar cada usuário e controlar seu acesso aos recursos disponíveis.

As senhas são armazenadas de forma protegida e o acesso aos recursos segue as permissões definidas na matriz de papéis e recursos. A autenticação multifator também é utilizada como camada adicional de proteção, quando disponível.

Os acessos são revogados quando um usuário deixa de exercer determinada função ou não possui mais autorização para utilizar o sistema.

Dessa forma, os mecanismos de autenticação e autorização garantem que cada usuário tenha acesso somente às funcionalidades necessárias para suas atividades.

### 2.6 Proteção dos dados no processamento

Durante o processamento, o sistema utiliza procedimentos de limpeza e transformação para reduzir a exposição de informações pessoais.

O pré-processamento remove os identificadores `ID` e `SEX`, transforma a idade em faixas etárias e aplica regras de padronização às variáveis categóricas.

Essas medidas contribuem para a minimização dos dados utilizados pelo modelo. Entretanto, as informações resultantes ainda podem permitir associações com indivíduos, dependendo do contexto, e por isso continuam recebendo proteção adequada.

Os dados utilizados no treinamento e nas predições seguem as regras de validação e qualidade definidas no projeto.

### 2.7 Conformidade com a LGPD

O tratamento dos dados considera os princípios da finalidade, adequação, necessidade, transparência, segurança e prevenção previstos na Lei Geral de Proteção de Dados Pessoais (LGPD).

O acesso às informações é limitado às atividades autorizadas, e os dados são utilizados para a finalidade de análise e previsão de risco de inadimplência.

O sistema também mantém documentação sobre o tratamento das informações e os mecanismos utilizados para proteger os dados pessoais.