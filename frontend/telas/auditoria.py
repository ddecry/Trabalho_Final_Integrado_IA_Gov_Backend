"""Histórico de predições com filtros.

O gestor vê as predições de todos. O analista vê só as dele:
quem garante isso é o back-end, esta tela só mostra o que receber.
"""
from datetime import datetime, time, timedelta, timezone

import pandas as pd
import streamlit as st

from servicos import api

gestor = st.session_state["perfil"] == "GESTOR"

if gestor:
    st.header("Auditoria")
    st.write("Histórico de todas as predições feitas no sistema.")
else:
    st.header("Minhas predições")
    st.write("Histórico das análises que você fez.")

col1, col2, col3, col4 = st.columns(4)
inicio = col1.date_input("De", value=None, format="DD/MM/YYYY")
fim = col2.date_input("Até", value=None, format="DD/MM/YYYY")
faixa = col3.selectbox("Faixa de risco", ["", "BAIXO", "MEDIO", "ALTO"],
                       format_func=lambda f: f.title() if f else "Todas")
# O back-end filtra usuário pelo ID. Só faz sentido para o gestor.
usuario_id = col4.number_input("ID do usuário", min_value=0, step=1, value=0,
                               help="0 = todos", disabled=not gestor)

# O back-end trabalha em UTC e o "fim" é exclusivo, então soma um dia
# para incluir o dia escolhido inteiro.
inicio_utc = datetime.combine(inicio, time.min, timezone.utc) if inicio else None
fim_utc = datetime.combine(fim + timedelta(days=1), time.min, timezone.utc) if fim else None

if inicio_utc and fim_utc and inicio_utc >= fim_utc:
    st.error("A data inicial precisa ser antes da final.")
    st.stop()

try:
    predicoes = api.listar_predicoes(inicio_utc, fim_utc, usuario_id or None, faixa or None)
except api.ErroApi as erro:
    st.error(str(erro))
    st.stop()

if not predicoes:
    st.info("Nenhuma predição encontrada.")
    st.stop()

tabela = pd.DataFrame(predicoes)
tabela["criadoEm"] = pd.to_datetime(tabela["criadoEm"]).dt.tz_convert("America/Sao_Paulo")
# Mostra a faixa com acento (o back-end manda MEDIO)
tabela["faixa"] = tabela["faixaRisco"].map({"BAIXO": "Baixo", "MEDIO": "Médio", "ALTO": "Alto"})
# Situação da revisão: vazio se ninguém pediu, senão PENDENTE ou CONCLUIDA
tabela["situacaoRevisao"] = tabela["revisao"].apply(
    lambda r: r["status"].title() if isinstance(r, dict) else "")

# Resumo rápido por faixa
c1, c2, c3, c4 = st.columns(4)
c1.metric("Total", len(tabela))
c2.metric("Risco alto", int((tabela["faixaRisco"] == "ALTO").sum()))
c3.metric("Risco médio", int((tabela["faixaRisco"] == "MEDIO").sum()))
c4.metric("Revisões pedidas", int((tabela["situacaoRevisao"] != "").sum()))

st.dataframe(
    tabela[["id", "criadoEm", "usuarioId", "faixa", "probabilidade",
            "versaoModelo", "situacaoRevisao"]],
    column_config={
        "id": "Predição",
        "criadoEm": st.column_config.DatetimeColumn("Data/hora", format="DD/MM/YYYY HH:mm"),
        "usuarioId": "Usuário (ID)",
        "faixa": "Faixa",
        "probabilidade": st.column_config.NumberColumn("Probabilidade", format="percent"),
        "versaoModelo": "Modelo",
        "situacaoRevisao": "Revisão",
    },
    hide_index=True,
)
if len(tabela) == 100:
    st.caption("Mostrando as 100 mais recentes. Use os filtros para refinar.")
