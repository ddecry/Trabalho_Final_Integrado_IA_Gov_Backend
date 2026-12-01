
# Governança de Dados

## 1. Introdução

Este documento apresenta as práticas de Governança de Dados propostas para o projeto de previsão de risco de inadimplência no cartão de crédito, desenvolvido com técnicas de Inteligência Artificial.

O objetivo é estabelecer responsabilidades, regras de acesso e medidas de segurança para garantir que os dados sejam utilizados de maneira adequada, controlada e transparente.

O projeto utiliza como referência a base **Default of Credit Card Clients**, disponibilizada pelo UCI Machine Learning Repository.

## 2. Papéis e responsabilidades

Considerando o cenário de utilização do sistema por uma instituição financeira, são definidos três papéis principais de Governança de Dados.

### 2.1 Data Owner

**Responsável proposto:** Gerente da área de Crédito.

É responsável por definir as finalidades do uso dos dados, autorizar sua utilização e estabelecer os requisitos necessários para o negócio.

No projeto, esse papel representa o responsável por definir como as informações serão utilizadas para auxiliar na identificação de riscos de inadimplência.

### 2.2 Data Steward

**Responsável proposto:** Analista de Governança ou Qualidade de Dados.

É responsável por manter a documentação dos dados, acompanhar sua qualidade, organizar o catálogo e o dicionário de dados e garantir que as informações estejam devidamente classificadas.

### 2.3 Data Custodian

**Responsável proposto:** Administrador de Banco de Dados ou equipe de TI.

É responsável pela parte técnica da proteção dos dados, incluindo armazenamento, backups, permissões de acesso, infraestrutura e segurança do banco de dados.

## 3. Agentes de tratamento segundo a LGPD

De acordo com a Lei Geral de Proteção de Dados Pessoais (Lei nº 13.709/2018), são considerados agentes de tratamento o controlador e o operador. O encarregado atua como canal de comunicação.

Para o cenário de utilização real do sistema, propõe-se a seguinte distribuição:

### 3.1 Controlador

**Responsável proposto:** Instituição financeira emissora do cartão.

É responsável por tomar as decisões referentes às finalidades e aos meios do tratamento dos dados pessoais.

### 3.2 Operador

**Responsável proposto:** Empresa contratada ou equipe responsável pela operação técnica do sistema, quando atuar sob as instruções do controlador.

É responsável por executar o tratamento dos dados conforme as instruções recebidas e as obrigações aplicáveis.

### 3.3 Encarregado

**Responsável proposto:** Profissional designado pela instituição financeira.

Atua como canal de comunicação entre o controlador, os titulares dos dados e a Autoridade Nacional de Proteção de Dados (ANPD), além de exercer as atribuições previstas na LGPD.

**Observação:** os responsáveis apresentados são uma proposta para o cenário hipotético do projeto. A definição efetiva depende de quem toma as decisões e de quem realiza o tratamento dos dados.

## 4. Matriz de acesso e permissões

O sistema deverá possuir diferentes níveis de acesso, de acordo com as responsabilidades de cada usuário.

| Recurso | Operador | Gestor/Auditor | Administrador |
|---|---|---|---|
| Realizar predições | Sim | Sim | Sim, quando necessário |
| Consultar próprias predições | Sim | Sim | Sim, quando necessário |
| Consultar histórico geral | Não | Sim | Acesso técnico justificado |
| Consultar documentação do modelo | Sim | Sim | Sim |
| Consultar registros de auditoria | Não | Sim | Sim |
| Gerenciar usuários | Não | Não | Sim |
| Alterar modelo em produção | Não | Não | Somente por processo controlado |

### 4.1 Regras de acesso

- Cada usuário deverá possuir uma conta individual.
- A autenticação deverá utilizar tokens JWT.
- As senhas deverão ser armazenadas utilizando hash seguro, como BCrypt.
- As permissões deverão ser verificadas no back-end.
- O operador deverá acessar somente os registros permitidos ao seu perfil.
- O gestor/auditor poderá consultar o histórico geral.
- O administrador será responsável pelo gerenciamento de usuários e permissões.
- Operações relevantes deverão ser registradas para auditoria.

O controle de acesso deverá seguir o princípio do menor privilégio, garantindo que cada usuário tenha acesso somente às funcionalidades necessárias para suas atividades.

## 5. Segurança e proteção dos dados

Para proteger as informações utilizadas pelo sistema, são propostas as seguintes medidas:

| Controle | Descrição |
|---|---|
| Criptografia em trânsito | Utilização de HTTPS/TLS para proteger a comunicação entre cliente, API e serviços. |
| Criptografia em repouso | Proteção do banco de dados e dos backups por meio de criptografia. |
| Autenticação | Utilização de JWT para autenticação dos usuários. |
| Proteção de senhas | Armazenamento de senhas utilizando BCrypt. |
| Controle de acesso | Restrição das funcionalidades conforme o perfil do usuário. |
| Registro de acessos | Registro de logins, consultas, alterações e operações relevantes. |
| Backup | Realização de cópias de segurança periódicas e controle de acesso aos arquivos. |
| DLP | Prevenção de vazamento por meio de restrições de exportação, monitoramento e proteção dos arquivos. |
| Minimização de dados | Utilização somente das informações necessárias para a finalidade do sistema. |

As medidas descritas representam controles propostos. Sua implementação deverá ser verificada no código e no ambiente de execução.

## 6. Proteção dos dados pessoais

A base utilizada contém informações financeiras e demográficas dos clientes.

Mesmo sendo disponibilizada publicamente pelo UCI Machine Learning Repository, devem ser adotados cuidados para evitar a exposição ou utilização indevida das informações.

As medidas propostas são:

- Remover o identificador ID dos atributos utilizados no treinamento do modelo.
- Não tentar identificar ou reidentificar os clientes presentes na base.
- Não utilizar informações pessoais desnecessárias.
- Restringir o acesso aos dados e aos históricos de predições.
- Evitar a exposição de registros individuais em relatórios públicos.
- Não inserir informações pessoais em logs ou mensagens de erro.
- Utilizar identificadores internos ou pseudônimos quando necessário.

A classificação dos atributos quanto à LGPD e à confidencialidade, assim como as justificativas de permanência de cada variável, deverá ser apresentada no catálogo de dados do projeto.

## 7. Considerações finais

A Governança de Dados é fundamental para garantir a utilização responsável das informações no sistema de previsão de inadimplência.

A definição dos papéis, o controle de acesso e as medidas de segurança contribuem para a proteção dos dados pessoais, a transparência e a confiabilidade do sistema.

## 8. Referências

- BRASIL. Lei nº 13.709, de 14 de agosto de 2018. Lei Geral de Proteção de Dados Pessoais (LGPD).
  https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm

- UCI MACHINE LEARNING REPOSITORY. Default of Credit Card Clients.
  https://archive.ics.uci.edu/dataset/350/default+of+credit+card+clients
