# Relatório de desenvolvimento do back-end Java

A branch `feat/backend-analises-e-predicoes` entrega o fluxo da API Java para cadastro de análises de crédito, inferência com o FastAPI, histórico e revisão humana. O fluxo atende os requisitos de integração e back-end das seções 7.2 a 7.4 do enunciado.

## O que foi desenvolvido

| Funcionalidade | Comportamento entregue |
|---|---|
| CRUD de análises | Controllers, serviços e repositórios cobrem criação, listagem paginada, consulta, atualização e exclusão lógica. O usuário autenticado é o autor da análise. |
| Banco e histórico | Uma análise pode ter várias predições. Cada execução bem-sucedida grava a entrada usada, o responsável, o resultado, a probabilidade, a faixa, os fatores, o aviso, a versão do modelo e o horário. A exclusão lógica retira a análise da listagem ativa e preserva seu histórico. |
| Integração com o modelo | O Java chama `POST /predict` e repassa os metadados do FastAPI. A URL e o tempo limite são configuráveis. Rejeição do modelo, resposta inválida, serviço indisponível e timeout têm respostas distintas. |
| Qualidade dos dados | A API usa o arquivo `quality_rules.json` do projeto para validar campos obrigatórios, tipos e domínios. Campos extras como `ID` e `SEX` são recusados. O mês de referência é opcional e tratado no Java. A API devolve os alertas de consistência e tempestividade sem impedir a análise de valores admitidos pelo catálogo. |
| Autenticação e autorização | Login com BCrypt e JWT, permissão conferida no banco e respostas JSON para `401` e `403`. Cada usuário edita e executa as próprias análises. O gestor pode consultar o histórico de todos, com filtros por período, usuário e faixa de risco. |
| Revisão humana | O usuário solicita uma revisão para uma predição própria. Um gestor diferente do responsável registra o parecer e o resultado `MANTIDA` ou `ALTERADA`. A API informa o prazo de 15 dias, a autoria e as datas, e inclui a revisão no histórico. |
| Auditoria e documentação | Os logs registram eventos de login, alterações de análises, predições, consultas ao histórico e revisões. Os campos do evento são a operação, os identificadores internos disponíveis e a data e hora do log. O Swagger descreve as rotas, a autenticação e os exemplos de entrada. |

## Decisões de implementação

- O CRUD usa uma entidade `Analise` separada de `Predicao`. O histórico salva uma cópia da entrada efetivamente usada no modelo. Uma atualização da análise ou um parecer humano preservam o resultado original e sua explicação.
- O Java segue o catálogo e exige `LIMIT_BAL >= 1`. `DATA_REFERENCIA` não faz parte do JSON enviado ao FastAPI. O dado de entrada usado pelo modelo, inclusive a idade recebida, fica no histórico com acesso restrito. A generalização da idade ocorre na pipeline.
- O papel de gestor amplia a leitura e habilita a revisão. Edição, exclusão, execução e solicitação de revisão continuam vinculadas ao titular do registro. Consultas individuais a registros de outros analistas retornam `404`.
- Uma revisão por predição e uma resolução por solicitação. A aplicação serializa operações concorrentes no banco para evitar duplicidade.
- Predições da estrutura anterior continuam consultáveis. O campo `analiseId` vem vazio nesses registros, pois a estrutura anterior não registrava esse relacionamento. Revisões antigas mantêm o status armazenado.

## Verificação

- `sh ./mvnw -B -ntp clean verify` executa 74 testes Java. São 52 testes unitários, 13 testes do cliente com servidor HTTP local de teste e 9 testes de integração com Spring e H2.
- Os testes unitários cobrem regras de entrada, propriedade e perfis, autenticação, execução e gravação do histórico, revisão, configuração inicial e paginação. Os testes de integração exercitam o CRUD, os códigos HTTP, filtros, Swagger, isolamento entre usuários e solicitações simultâneas de revisão.
- Os cinco testes existentes do FastAPI passaram. Uma demonstração com PostgreSQL 16 local via TLS e FastAPI real v1.1.0 validou o início em um banco criado pela versão anterior, a leitura da predição legada, a gravação de duas novas predições com riscos baixo e alto, a revisão e a preservação do histórico após arquivamento.
- O JaCoCo mediu **98,05% das linhas** e **96,60% dos desvios condicionais** na execução conjunta da suíte Java. O relatório detalhado é gerado em `backend/inadimplencia-api/target/site/jacoco/index.html` após `verify`.

## Operação

O [README](../../README.md) descreve a configuração e a demonstração local. A execução em ambiente compartilhado depende de credenciais PostgreSQL ou Supabase, HTTPS no ambiente de publicação e configuração do destino dos logs. Para operação contínua, a política de anonimização do histórico após cinco anos ainda precisa de um procedimento de execução. O prazo da revisão é apresentado na API e o acompanhamento é feito pelo gestor.

Fontes do projeto. [Catálogo e regras de qualidade](../governanca/catalogo_dados.md#6-regras-de-qualidade) · [Papéis e segurança](../governanca/papeis_e_segurança_da_informação.md#2-segurança-e-controle-de-acesso) · [Proteção de dados e revisão](../governanca/protecao_dados.md#6-retenção-e-descarte) · [Manual de integração do modelo](../../ml/inadimplencia-model/manual_api.md)
