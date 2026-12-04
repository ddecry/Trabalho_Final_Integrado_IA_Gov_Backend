# Previsão de Inadimplência no Cartão de Crédito

**Trabalho Final Integrado — Inteligência Artificial · Governança de Dados · Desenvolvimento Back-end**
Centro Universitário Santo Agostinho (UNIFSA) — Engenharia de Software

## 🌐 Sistema publicado

| Parte | Endereço |
|---|---|
| Aplicação web (Streamlit) | https://risco-inadimplencia.streamlit.app |
| API Java (Swagger) | https://inadimplencia-api.onrender.com/swagger-ui/index.html |
| API do modelo | https://inadimplencia-modelo.onrender.com/docs |

Os serviços ficam no plano gratuito do Render e "dormem" depois de 15 minutos sem uso, então a primeira requisição pode levar até 1 minuto. O banco é um PostgreSQL no Supabase. Detalhes em [docs/deploy.md](docs/deploy.md).

---

## 📌 Sobre o projeto

Este projeto é um **sistema de apoio à decisão** para uma emissora de cartão de crédito. A ideia é ajudar o analista de crédito a identificar, **antes do vencimento**, quais clientes têm maior chance de não pagar a próxima fatura.

Com essa informação, a emissora pode agir com antecedência, por exemplo oferecendo uma renegociação ao cliente ou revendo o limite concedido. Assim evita a inadimplência em vez de apenas cobrá-la depois.

O sistema **não toma decisões sozinho**. Ele apresenta uma estimativa de risco e os motivos por trás dela, e a decisão final é sempre de uma pessoa.

## 🎯 Contexto e variante

| | |
|---|---|
| **Contexto** | 3 — Risco de inadimplência no cartão de crédito |
| **Variante** | **A** — O cliente deixará de pagar a próxima fatura, considerando seu histórico de pagamentos? |
| **Quem usa** | Analista de crédito e equipe de cobrança da emissora |
| **O que é analisado** | Um cliente por vez |
| **O que o modelo prevê** | Se o cliente ficará inadimplente no mês seguinte (sim ou não), com uma probabilidade associada |

### Por que a variante A?
A variante A usa o **comportamento recente do cliente**: os pagamentos em dia ou atrasados, o valor das faturas e quanto foi pago nos últimos seis meses. Essas informações costumam indicar risco de inadimplência muito melhor do que só os dados cadastrais. Por isso a variante A é mais útil para quem trabalha com cobrança e renegociação.

## 🗂️ Base de dados

**[Default of Credit Card Clients](https://archive.ics.uci.edu/dataset/350/default+of+credit+card+clients)** — UCI Machine Learning Repository

- **30.000 clientes** de um banco de Taiwan, com dados de abril a setembro de 2005
- **23 atributos**, com valores em dólares de Taiwan (NT$):
  - **Limite de crédito** concedido
  - **Dados cadastrais:** sexo, escolaridade, estado civil e idade
  - **Situação de pagamento** em cada um dos últimos 6 meses (em dia ou quantos meses de atraso)
  - **Valor da fatura** em cada um dos últimos 6 meses
  - **Valor pago** em cada um dos últimos 6 meses
- **Alvo:** inadimplência no mês seguinte (1 = sim, 0 = não)

A base tem inconsistências reais, como códigos que não aparecem no dicionário oficial. Tratá-las faz parte do trabalho.

> Os dados brutos **não são versionados** neste repositório. O script `ml/inadimplencia-model/src/download.py` baixa a base da UCI e confere o hash do arquivo.

## ⚙️ Como o sistema funciona

```
┌──────────────────┐
│  Dados brutos    │  Base da UCI
└────────┬─────────┘
         │  Governança: catálogo, classificação LGPD,
         │  proteção de dados pessoais, regras de qualidade
         ▼
┌──────────────────┐
│  Dados tratados  │
└────────┬─────────┘
         │  Treino: pré-processamento + classificador
         │  (Pipeline do scikit-learn)
         ▼
┌──────────────────┐
│  Modelo de IA    │  Modelo salvo + metadados + esquema de entrada
└────────┬─────────┘
         │
         ▼
┌──────────────────┐
│  API REST (Java) │  Login, perfis de acesso, cadastro das análises,
│                  │  validação dos dados, histórico de predições
└────────┬─────────┘
         │
         ▼
┌──────────────────┐
│  Aplicação web   │  Usada pelo analista e pelo gestor/auditor
└──────────────────┘
```

### Passo a passo de uso

1. O **analista de crédito** entra no sistema e preenche os dados do cliente.
2. A **API confere os dados** com as regras de qualidade. Se algo estiver errado, por exemplo um valor negativo ou um campo faltando, ela devolve uma mensagem clara.
3. O **modelo calcula o risco** e a API devolve:
   - a **faixa de risco**: baixo, médio ou alto;
   - os **principais fatores** que levaram ao resultado, como "atrasou as duas últimas faturas";
   - um aviso de que o resultado é **apenas apoio à decisão**.
4. Se discordar do resultado, o analista pode **solicitar revisão humana**.
5. Toda predição fica registrada com a entrada, o resultado, a versão do modelo, o usuário e a data e hora.
6. O **gestor/auditor** acompanha o histórico completo, filtra por período, usuário e faixa de risco, e vê os pedidos de revisão.

## 👥 Perfis de acesso

| Ação | Analista (operador) | Gestor / Auditor |
|---|:---:|:---:|
| Fazer uma predição | ✅ | ✅ |
| Ver as próprias predições | ✅ | ✅ |
| Solicitar revisão humana | ✅ | ✅ |
| Ver o histórico de todos os usuários | ❌ | ✅ |
| Acompanhar pedidos de revisão | ❌ | ✅ |
| Ver a documentação do modelo | ✅ | ✅ |

As permissões são verificadas **no back-end**, não só na interface.

## 🖥️ Telas

| Tela | O que mostra |
|---|---|
| **Login** | Acesso com e-mail e senha para os perfis analista e gestor/auditor |
| **Predição** | Formulário com os dados do cliente, validado antes de enviar |
| **Resultado** | Faixa de risco em linguagem simples, principais fatores, aviso de apoio à decisão e botão "Solicitar revisão humana" |
| **Auditoria** | Histórico de predições com filtros e indicação dos pedidos de revisão (só gestor) |
| **Transparência** | Resumo do modelo para o usuário: dados usados, desempenho e limitações |
| **Privacidade** | Quais dados o sistema coleta, para quê, por quanto tempo e quem tem acesso |

## 🔒 Privacidade e LGPD

O sistema trata dados pessoais e financeiros, por isso seguimos os princípios da LGPD, principalmente **finalidade, necessidade e segurança**:

- Cada atributo é classificado como dado pessoal, dado pessoal sensível ou dado não pessoal, e por nível de confidencialidade.
- Atributos que podem identificar alguém ou gerar discriminação são **removidos ou generalizados**, por exemplo transformando a idade em faixas.
- Todo atributo mantido no modelo tem uma justificativa documentada.
- Senhas são armazenadas com hash (BCrypt) e o acesso é controlado por token (JWT).

Documentos de governança ([índice com os itens da Seção 6](docs/governanca/README.md)):
[catálogo de dados](docs/governanca/catalogo_dados.md) ·
[classificação LGPD](docs/governanca/classificacao_lgpd.md) ·
[proteção de dados](docs/governanca/protecao_dados.md) ·
[linhagem](docs/governanca/linhagem_dados.md) ·
[papéis e segurança](docs/governanca/papeis_e_segurança_da_informação.md)

## 🧰 Tecnologias

| Parte | Tecnologias |
|---|---|
| Modelo de IA | Python, pandas, scikit-learn, FastAPI |
| Back-end | Java, API REST, banco de dados relacional, JWT, Swagger/OpenAPI |
| Front-end | Python, Streamlit, requests |
| Deploy | Render (APIs), Streamlit Community Cloud (front), Supabase (PostgreSQL) |

## 📁 Estrutura do repositório

```
ml/inadimplencia-model/
  src/         download da base e regras de qualidade
  notebooks/   análise exploratória e qualidade dos dados
  model/       treino (train.py), API do modelo (api.py) e artefatos
  regras/      quality_rules.json (usado também pela API Java)
  reports/     relatórios de qualidade, k-anonimato e importância
backend/       API REST em Java (Spring Boot)
frontend/      aplicação web em Streamlit
docs/          governança, model card, back-end e deploy
render.yaml    configuração do deploy no Render
```

## 🧠 Requisitos de IA do enunciado

Como cada item da Seção 5 do enunciado (nível básico) foi atendido. Os detalhes estão no [model card](docs/ia/model_card.md).

| # | Requisito | Como fizemos |
|---|---|---|
| 1 | **Definição do problema e métrica** | Alvo: não pagar a próxima fatura. Usuário: analista de crédito. O erro mais caro é o **falso negativo** (deixar passar quem vai atrasar), por isso a métrica principal é o **recall**. |
| 2 | **Vazamento de dados** | Removidas `ID` (identificador), `SEX` (risco de discriminação) e o próprio alvo. `AGE` vira faixa etária. As demais colunas são de meses anteriores à fatura prevista. Tabela com a justificativa de cada uma no model card. |
| 3 | **Pipeline** | Um único `Pipeline` com a limpeza/LGPD, `ColumnTransformer` (OneHotEncoder + RobustScaler) e o classificador. O modelo salvo recebe os dados no formato original. |
| 4 | **Comparação de modelos** | `DummyClassifier` (baseline) × Regressão Logística × RandomForest × HistGradientBoosting, com validação cruzada estratificada de 5 folds. 20% dos dados ficam separados e só são usados na avaliação final. |
| 5 | **Desbalanceamento, limiar e faixas** | `class_weight="balanced"`. O limiar (0,43) é o maior que ainda pega 70% dos inadimplentes na validação. Faixas: baixo < 0,43 ≤ médio < 0,65 ≤ alto. |
| 6 | **Explicabilidade** | Global: importância por permutação ([reports/importancia_global.csv](ml/inadimplencia-model/reports/importancia_global.csv)). Local: até 3 fatores do próprio cliente em cada predição, mostrados na tela de resultado. |
| 7 | **Model card** | [docs/ia/model_card.md](docs/ia/model_card.md): finalidade, dados, métricas, limitações, usos indevidos e versão. |
| 8 | **Análise de erros** (extra) | `model/analise_erros.py`: o modelo erra mais com quem estava em dia/rotativo em setembro e atrasou depois, e com clientes de limite alto. Taxas de erro parecidas entre faixas de idade e sexo. Detalhes no model card, seção 7.5. |
| 9 | **Hiperparâmetros** (extra) | `RandomizedSearchCV` para cada modelo; espaço de busca em `model/train.py`. |

## 📊 Resultados do modelo

Versão **1.2.0**, RandomForest, avaliado no conjunto de teste (5.993 clientes que o modelo nunca viu):

| Métrica | Valor | O que significa |
|---|---:|---|
| **Recall** | **68,6%** | De cada 100 clientes que atrasaram, o modelo apontou 69 |
| Precisão | 40,1% | De cada 10 clientes apontados, 4 realmente atrasaram |
| ROC-AUC | 0,775 | Capacidade de separar bons e maus pagadores (0,5 = chute) |

| Modelo (validação cruzada) | ROC-AUC |
|---|---:|
| DummyClassifier (baseline) | 0,500 |
| Regressão Logística | 0,767 |
| HistGradientBoosting | 0,788 |
| **RandomForest** | **0,789** |

O atributo que mais pesa é a situação do pagamento no mês mais recente (`PAY_0`), seguido do limite de crédito e do pagamento do mês anterior. Escolaridade, estado civil e faixa etária quase não influenciam.

Na versão 1.1.0 o limiar era escolhido pelo F1 (0,58) e o recall era de só 54%. Ao trocar o critério pelo recall, o modelo passou a encontrar 15 pontos percentuais a mais de inadimplentes, aceitando mais alarmes falsos.

## ⚠️ Limitações

- A base é de **Taiwan, 2005**. O comportamento de clientes brasileiros de hoje pode ser diferente.
- O modelo ainda deixa passar cerca de **3 em cada 10 inadimplentes** e gera bastante alarme falso (precisão de 40%).
- Um resultado "Baixo" não garante pagamento: o modelo deixa passar a maioria dos clientes que estavam em dia em setembro e atrasaram depois.
- As faixas de risco são uma escolha do projeto, não uma regra do mercado.
- Os fatores explicativos são regras sobre os dados do cliente, não uma explicação exata de cada árvore do modelo.
- No deploy gratuito, a primeira chamada depois de um tempo parado é lenta.

Por isso o resultado é sempre **apoio à decisão**: o analista pode pedir revisão humana e o gestor registra o parecer.

## ▶️ Como executar

### Banco e variáveis de ambiente

O back-end usa **Java 25**, Maven Wrapper e PostgreSQL com TLS. Clone o repositório completo, pois o build Java empacota o arquivo de regras da pasta `ml/`. Copie `backend/inadimplencia-api/.env.example` para `backend/inadimplencia-api/.env` e configure o acesso a um PostgreSQL com TLS habilitado, como o Supabase.

| Variável | Uso |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexão JDBC, usuário e senha. A URL do exemplo usa `sslmode=require`. |
| `JWT_SECRET` | Segredo aleatório com pelo menos 32 bytes. Gere com `openssl rand -hex 32`. |
| `JWT_EXPIRATION_MINUTES` | Validade do JWT. Padrão de 60 minutos. |
| `MODEL_URL`, `MODEL_TIMEOUT` | Endereço e tempo limite do FastAPI. Padrões `http://127.0.0.1:8000` e `5s`. |
| `CORS_ALLOWED_ORIGINS` | Origens autorizadas do front-end, separadas por vírgula. |
| `SEED_GESTOR_EMAIL`, `SEED_GESTOR_SENHA`, `SEED_ANALISTA_EMAIL`, `SEED_ANALISTA_SENHA` | Contas iniciais de demonstração. Preencha as duas senhas com e-mails distintos ou deixe ambas vazias para desativar o seed. |

O Hibernate cria e atualiza as tabelas em desenvolvimento. Use um banco dedicado à aplicação. O arquivo `.env` fica fora do Git.

### Modelo e API Java

Na raiz, configure um ambiente virtual Python 3.13 e suba o modelo.

```bash
python3.13 -m venv .venv
source .venv/bin/activate
python -m pip install -r requirements.txt
python ml/inadimplencia-model/src/download.py      # baixa a base da UCI
python ml/inadimplencia-model/model/train.py       # (opcional) retreina o modelo
python -m uvicorn api:app --app-dir ml/inadimplencia-model/model --host 127.0.0.1 --port 8000
```

Em outro terminal, suba a API Java.

```bash
cd backend/inadimplencia-api
sh ./mvnw spring-boot:run
```

Abra o [Swagger da API Java](http://localhost:8080/swagger-ui/index.html). Execute `POST /auth/login` com `email` e `senha` da conta configurada no seed. Copie o campo `token` para o botão **Authorize**, que aplica o cabeçalho `Authorization: Bearer <token>` às rotas protegidas.

| Operação | Rotas |
|---|---|
| Cadastrar e gerenciar análises | `POST /analises`, `GET /analises`, `GET /analises/{id}`, `PUT /analises/{id}`, `DELETE /analises/{id}` |
| Executar o modelo e consultar o histórico | `POST /analises/{id}/predicoes`, `GET /analises/{id}/predicoes`, `GET /predicoes/{id}`, `GET /predicoes` |
| Solicitar e consultar revisão | `POST /predicoes/{id}/revisao`, `GET /predicoes/{id}/revisao` |
| Acompanhar e resolver revisões como gestor | `GET /gestor/revisoes`, `PUT /gestor/revisoes/{id}` |
| Consultar versão, métricas e esquema do modelo | `GET /modelo/metadados` |

O exemplo de `POST /analises` no Swagger contém os 22 campos financeiros e demográficos do contrato. Use um título interno sem dados identificadores do cliente. `dataReferencia` é opcional e segue o formato `AAAA-MM`. O analista consulta seus próprios registros. O gestor pode consultar todos, filtrar o histórico por `inicio`, `fim`, `usuarioId` e `faixaRisco` e resolver pedidos de outros usuários. As datas dos filtros usam ISO-8601, com início inclusivo e fim exclusivo.

### Testes

Execute a suíte Java com H2 e um servidor HTTP de teste para o modelo. O relatório JaCoCo é gerado em `backend/inadimplencia-api/target/site/jacoco/index.html`.

```bash
cd backend/inadimplencia-api
sh ./mvnw clean verify
```

### Front-end

Com o modelo e a API Java rodando:

```bash
pip install -r frontend/requirements.txt
streamlit run frontend/app.py
```

O front usa `BACKEND_URL` (padrão `http://localhost:8080`). Para testar sem o back-end, use `MODO_SEM_BACKEND=true`. Mais detalhes em [frontend/README.md](frontend/README.md).

O [relatório do back-end](docs/backend/relatorio_backend_java.md) descreve o fluxo entregue, os critérios verificados e os pontos de operação.

## 👨‍💻 Equipe

| Integrante | Responsabilidade |
|---|---|
| Arthur | Modelo de IA · Front-end · README |
| Daniel | Back-end |
| Davi | Dados e qualidade |
| Luis | Governança e model card |
| Saulo | Back-end |
| Vinicius | Modelo de IA |

## 🤖 Uso de IA generativa

Ferramentas de IA generativa foram utilizadas como apoio na revisão de código, na elaboração de testes e na documentação do projeto. Todo o conteúdo foi analisado, validado e ajustado pela equipe, que é responsável pelo resultado final.

## 📚 Referências

- Yeh, I. C.; Lien, C. H. (2009). The comparisons of data mining techniques for the predictive accuracy of probability of default of credit card clients. *Expert Systems with Applications*, 36(2), 2473–2480.
- UCI Machine Learning Repository — [Default of Credit Card Clients](https://archive.ics.uci.edu/dataset/350/default+of+credit+card+clients).
- Lei nº 13.709/2018 — Lei Geral de Proteção de Dados Pessoais (LGPD).
