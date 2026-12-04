# Front-end (Streamlit)

Telas do sistema: login, nova análise e resultado, histórico/auditoria,
revisões (só gestor), transparência e privacidade.

## Estrutura

```
frontend/
  app.py            # entrada: login e menu conforme o perfil
  config.py         # endereços das APIs e modo sem back-end
  servicos/api.py   # todas as chamadas HTTP ficam aqui
  telas/            # uma tela por arquivo
```

## Como rodar

```bash
pip install -r frontend/requirements.txt
streamlit run frontend/app.py
```

Precisa do back-end Java em `http://localhost:8080` e da API do modelo em
`http://localhost:8000` (ver `ml/inadimplencia-model/manual_api.md`).

### Sem o back-end Java

Para testar só as telas, com a API do modelo rodando:

```bash
# Linux/Mac
MODO_SEM_BACKEND=true streamlit run frontend/app.py
# Windows (PowerShell)
$env:MODO_SEM_BACKEND="true"; streamlit run frontend/app.py
```

Usuários de teste: `analista@teste.com` e `gestor@teste.com`, senha `123456`.
Nesse modo o histórico fica só na sessão do navegador.

## Variáveis de ambiente

| Variável | Padrão | Para quê |
|---|---|---|
| `BACKEND_URL` | `http://localhost:8080` | API Java |
| `MODELO_URL` | `http://localhost:8000` | API do modelo |
| `MODO_SEM_BACKEND` | `false` | Login simulado e predição direto no modelo |

## Endpoints do back-end usados

| Tela | Endpoint |
|---|---|
| Login | `POST /auth/login` → `{token, perfil}` (ANALISTA ou GESTOR) |
| Nova análise | `POST /analises` e `POST /analises/{id}/predicoes` |
| Pedir revisão | `POST /predicoes/{id}/revisao` |
| Histórico / Auditoria | `GET /predicoes?inicio&fim&usuarioId&faixaRisco` |
| Revisões (gestor) | `GET /gestor/revisoes?status` e `PUT /gestor/revisoes/{id}` |
| Transparência | `GET /modelo/metadados` |
