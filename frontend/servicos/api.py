"""Funções que conversam com as APIs.

As telas não chamam o requests direto, sempre passam por aqui.
Assim, se mudar alguma rota do back-end, é só ajustar este arquivo.

Os dicionários devolvidos seguem o formato do back-end Java (camelCase),
por exemplo: {"id", "faixaRisco", "probabilidade", "principaisFatores", ...}.
No modo sem back-end, as respostas são montadas no mesmo formato para
as telas não precisarem saber em qual modo estão.
"""
from datetime import datetime, timezone

import requests
import streamlit as st

from config import BACKEND_URL, MODELO_URL, MODO_SEM_BACKEND, TIMEOUT


class ErroApi(Exception):
    """Erro com uma mensagem que já pode ser mostrada para o usuário."""


def _cabecalhos():
    # Todo endpoint protegido precisa do token JWT recebido no login
    token = st.session_state.get("token")
    return {"Authorization": f"Bearer {token}"} if token else {}


def _tratar_resposta(resposta):
    """Devolve o JSON da resposta ou levanta ErroApi com uma mensagem clara."""
    if resposta.ok:
        return resposta.json() if resposta.content else None

    if resposta.status_code == 401 and "token" in st.session_state:
        raise ErroApi("Sessão expirada. Saia e entre novamente.")
    if resposta.status_code == 403:
        raise ErroApi("Seu perfil não tem permissão para esta ação.")

    # O back-end devolve {"mensagem": "...", "campos": {"campo": "erro"}}
    try:
        corpo = resposta.json()
    except ValueError:
        corpo = {}
    mensagem = corpo.get("mensagem") or corpo.get("detail") or "falha na requisição."
    campos = corpo.get("campos") or {}
    if campos:
        mensagem += " " + "; ".join(f"{campo}: {erro}" for campo, erro in campos.items())
    raise ErroApi(mensagem)


def _requisicao(metodo, url, **kwargs):
    try:
        resposta = requests.request(metodo, url, timeout=TIMEOUT, **kwargs)
    except requests.ConnectionError:
        raise ErroApi(f"Não foi possível conectar em {url}. A API está rodando?")
    except requests.Timeout:
        raise ErroApi("A API demorou demais para responder.")
    return _tratar_resposta(resposta)


def _agora():
    return datetime.now(timezone.utc).isoformat(timespec="seconds")


# ---------------------------------------------------------------- login

# Usuários de teste do modo sem back-end (não existem no sistema de verdade)
_USUARIOS_DEMO = {
    "analista@teste.com": {"id": 1, "perfil": "ANALISTA"},
    "gestor@teste.com": {"id": 2, "perfil": "GESTOR"},
}


def login(email, senha):
    """Retorna {"token", "perfil"}. Perfil é ANALISTA ou GESTOR."""
    if MODO_SEM_BACKEND:
        usuario = _USUARIOS_DEMO.get(email)
        if not usuario or senha != "123456":
            raise ErroApi("E-mail ou senha inválidos.")
        st.session_state["usuario_id_demo"] = usuario["id"]
        return {"token": "demo", "perfil": usuario["perfil"]}

    return _requisicao("POST", f"{BACKEND_URL}/auth/login",
                       json={"email": email, "senha": senha})


# ------------------------------------------------------------ predições

def nova_predicao(titulo, dados_cliente):
    """Cadastra a análise e roda o modelo. Devolve a predição gerada."""
    if MODO_SEM_BACKEND:
        return _predicao_demo(titulo, dados_cliente)

    # 1) grava a análise (título + dados do cliente)
    analise = _requisicao("POST", f"{BACKEND_URL}/analises",
                          json={"titulo": titulo, "dados": dados_cliente},
                          headers=_cabecalhos())
    # 2) pede para o back-end rodar o modelo sobre ela
    return _requisicao("POST", f"{BACKEND_URL}/analises/{analise['id']}/predicoes",
                       headers=_cabecalhos())


def solicitar_revisao(predicao_id, motivo):
    if MODO_SEM_BACKEND:
        for predicao in st.session_state.get("historico_demo", []):
            if predicao["id"] == predicao_id:
                predicao["revisao"] = {
                    "id": predicao_id, "predicaoId": predicao_id,
                    "solicitanteId": predicao["usuarioId"], "motivo": motivo,
                    "status": "PENDENTE", "resultado": None, "justificativa": None,
                    "criadoEm": _agora(),
                }
                return predicao["revisao"]
        raise ErroApi("Predição não encontrada.")

    return _requisicao("POST", f"{BACKEND_URL}/predicoes/{predicao_id}/revisao",
                       json={"motivo": motivo}, headers=_cabecalhos())


def listar_predicoes(inicio=None, fim=None, usuario_id=None, faixa=None):
    """Histórico de predições. O analista só recebe as dele (o back-end filtra).

    inicio/fim são datetime em UTC; o fim é exclusivo.
    """
    if MODO_SEM_BACKEND:
        historico = st.session_state.get("historico_demo", [])
        return [
            p for p in historico
            if (not inicio or p["criadoEm"] >= inicio.isoformat(timespec="seconds"))
            and (not fim or p["criadoEm"] < fim.isoformat(timespec="seconds"))
            and (not usuario_id or p["usuarioId"] == usuario_id)
            and (not faixa or p["faixaRisco"] == faixa)
        ]

    parametros = {
        "inicio": inicio.strftime("%Y-%m-%dT%H:%M:%SZ") if inicio else None,
        "fim": fim.strftime("%Y-%m-%dT%H:%M:%SZ") if fim else None,
        "usuarioId": usuario_id,
        "faixaRisco": faixa,
        "tamanho": 100,  # máximo aceito pelo back-end
    }
    # Não manda filtro vazio na URL
    parametros = {chave: valor for chave, valor in parametros.items() if valor}
    pagina = _requisicao("GET", f"{BACKEND_URL}/predicoes",
                         params=parametros, headers=_cabecalhos())
    return pagina["conteudo"]


# ------------------------------------------------- revisões (só gestor)

def listar_revisoes(status=None):
    """Pedidos de revisão. status: PENDENTE, CONCLUIDA ou None para todos."""
    if MODO_SEM_BACKEND:
        revisoes = [p["revisao"] for p in st.session_state.get("historico_demo", [])
                    if p.get("revisao")]
        return [r for r in revisoes if not status or r["status"] == status]

    parametros = {"status": status, "tamanho": 100}
    parametros = {chave: valor for chave, valor in parametros.items() if valor}
    pagina = _requisicao("GET", f"{BACKEND_URL}/gestor/revisoes",
                         params=parametros, headers=_cabecalhos())
    return pagina["conteudo"]


def resolver_revisao(revisao_id, resultado, justificativa):
    """resultado: MANTIDA ou ALTERADA."""
    if MODO_SEM_BACKEND:
        for revisao in listar_revisoes():
            if revisao["id"] == revisao_id:
                revisao.update(status="CONCLUIDA", resultado=resultado,
                               justificativa=justificativa, resolvidoEm=_agora())
                return revisao
        raise ErroApi("Revisão não encontrada.")

    return _requisicao("PUT", f"{BACKEND_URL}/gestor/revisoes/{revisao_id}",
                       json={"resultado": resultado, "justificativa": justificativa},
                       headers=_cabecalhos())


# --------------------------------------------------------------- modelo

def dados_do_modelo():
    """Métricas e versão do modelo: {"metadata": {...}, "schema": {...}}."""
    if MODO_SEM_BACKEND:
        return _requisicao("GET", f"{MODELO_URL}/metadata")
    # O back-end repassa o /metadata da API do modelo
    return _requisicao("GET", f"{BACKEND_URL}/modelo/metadados", headers=_cabecalhos())


# ------------------------------------------------ modo sem back-end

def _predicao_demo(titulo, dados_cliente):
    """Chama o modelo direto e monta a resposta no formato do back-end."""
    resultado = _requisicao("POST", f"{MODELO_URL}/predict", json=dados_cliente)
    historico = st.session_state.setdefault("historico_demo", [])
    predicao = {
        "id": len(historico) + 1,
        "analiseId": len(historico) + 1,
        "usuarioId": st.session_state["usuario_id_demo"],
        "criadoEm": _agora(),
        "entrada": dados_cliente,
        "inadimplentePrevisto": resultado["inadimplente_previsto"],
        "probabilidade": resultado["probabilidade_inadimplencia"],
        "faixaRisco": resultado["faixa_risco"],
        "principaisFatores": resultado["principais_fatores"],
        "versaoModelo": resultado["versao_modelo"],
        "aviso": resultado["aviso"],
        "alertas": [],
        "revisao": None,
    }
    historico.append(predicao)
    return predicao
