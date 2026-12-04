# Previsão de Inadimplência no Cartão de Crédito

**Trabalho Final Integrado — Inteligência Artificial · Governança de Dados · Desenvolvimento Back-end**
Centro Universitário Santo Agostinho (UNIFSA) — Engenharia de Software

> 🚧 **Em desenvolvimento.** Este documento descreve o sistema que estamos construindo. As seções marcadas com _(em andamento)_ serão completadas ao longo do projeto.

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

> Os dados brutos **não são versionados** neste repositório. Os scripts da pasta `data/` fazem o download e o tratamento.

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

_(Detalhes no documento de governança — em andamento)_

## 🧰 Tecnologias

| Parte | Tecnologias |
|---|---|
| Modelo de IA | Python, pandas, scikit-learn |
| Back-end | Java, API REST, banco de dados relacional, JWT, Swagger/OpenAPI |
| Front-end | _(em andamento)_ |

## 📁 Estrutura do repositório

```
data/        scripts para baixar e tratar os dados
notebooks/   análise exploratória, governança e modelagem
model/       modelo treinado, metadados e model card
docs/        documento de governança de dados
backend/     API REST em Java
frontend/    aplicação web
```

## 📊 Resultados do modelo
_(em andamento)_

## ⚠️ Limitações
_(em andamento)_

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

OpenAI Codex foi usado para desenvolver e revisar o CRUD de análises, a integração Java com o modelo, o histórico, a revisão humana, os testes automatizados e a documentação do back-end. A seção pode ser complementada com as ferramentas usadas nas demais partes do projeto.

## 📚 Referências

- Yeh, I. C.; Lien, C. H. (2009). The comparisons of data mining techniques for the predictive accuracy of probability of default of credit card clients. *Expert Systems with Applications*, 36(2), 2473–2480.
- UCI Machine Learning Repository — [Default of Credit Card Clients](https://archive.ics.uci.edu/dataset/350/default+of+credit+card+clients).
- Lei nº 13.709/2018 — Lei Geral de Proteção de Dados Pessoais (LGPD).
