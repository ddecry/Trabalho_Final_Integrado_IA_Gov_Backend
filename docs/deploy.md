# Deploy

| Parte | Onde | Observação |
|---|---|---|
| Banco | Supabase (PostgreSQL) | Mesmo banco usado no desenvolvimento do back-end |
| API do modelo (Python) | Render — serviço `inadimplencia-modelo` | Definido no `render.yaml` |
| Back-end (Java) | Render — serviço `inadimplencia-api` (Docker) | Definido no `render.yaml` |
| Front-end (Streamlit) | Streamlit Community Cloud | Arquivo principal: `frontend/app.py` |

> O plano gratuito do Render desliga o serviço depois de 15 min sem uso.
> A primeira requisição depois disso pode levar perto de 1 minuto.

## 1. Render (modelo + back-end)

1. Entrar em https://render.com com a conta do GitHub.
2. **New → Blueprint** e escolher este repositório. O Render lê o `render.yaml` e cria os dois serviços.
3. Preencher as variáveis marcadas como secretas:

| Variável | Valor |
|---|---|
| `DB_URL` | `jdbc:postgresql://<host do pooler do Supabase>:5432/postgres?sslmode=require` |
| `DB_USER` | usuário do Supabase (`postgres.<id do projeto>`) |
| `DB_PASSWORD` | senha do banco |
| `SEED_GESTOR_SENHA` / `SEED_ANALISTA_SENHA` | senhas dos usuários iniciais |
| `MODEL_URL` | URL pública do serviço `inadimplencia-modelo` (ex.: `https://inadimplencia-modelo.onrender.com`) |

O `JWT_SECRET` é gerado pelo próprio Render.

4. Conferir: `https://<api>.onrender.com/swagger-ui.html` e `https://<modelo>.onrender.com/health`.

## 2. Streamlit Community Cloud (front-end)

1. Entrar em https://share.streamlit.io com a conta do GitHub.
2. **Create app** → repositório, branch `main`, arquivo `frontend/app.py`.
3. Em **Advanced settings → Secrets**, colar (o Streamlit expõe isso como variável de ambiente):

```
BACKEND_URL = "https://<api>.onrender.com"
```

4. Entrar com os usuários criados pelo back-end (`gestor@unifsa.edu.br` e `analista@unifsa.edu.br`).
