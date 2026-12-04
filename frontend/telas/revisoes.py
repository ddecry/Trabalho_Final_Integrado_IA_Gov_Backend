"""Pedidos de revisão humana (LGPD, art. 20). Só para o perfil gestor.

O gestor lê o motivo do analista e registra um parecer:
MANTIDA (concorda com o modelo) ou ALTERADA (discorda).
Regra do back-end: o gestor não pode revisar uma predição feita ou pedida por ele mesmo.
"""
from datetime import datetime
from zoneinfo import ZoneInfo

import streamlit as st

from servicos import api

st.header("Revisões")
st.write("Pedidos de revisão humana feitos pelos analistas. Prazo de resposta: 15 dias.")

status = st.radio("Mostrar", ["PENDENTE", "CONCLUIDA", ""], horizontal=True,
                  format_func=lambda s: {"PENDENTE": "Pendentes", "CONCLUIDA": "Concluídas",
                                         "": "Todas"}[s])

try:
    revisoes = api.listar_revisoes(status or None)
except api.ErroApi as erro:
    st.error(str(erro))
    st.stop()

if not revisoes:
    st.info("Nenhum pedido de revisão.")
    st.stop()


def data_br(texto):
    """Converte '2026-12-03T15:20:00Z' (UTC) em '03/12/2026' no horário de Brasília."""
    if not texto:
        return "-"
    data = datetime.fromisoformat(texto.replace("Z", "+00:00"))
    return data.astimezone(ZoneInfo("America/Sao_Paulo")).strftime("%d/%m/%Y")


for revisao in revisoes:
    titulo = f"Predição {revisao['predicaoId']} · pedido em {data_br(revisao['criadoEm'])}"
    with st.expander(titulo, expanded=revisao["status"] == "PENDENTE"):
        st.write(f"**Motivo do analista (ID {revisao['solicitanteId']}):** {revisao['motivo']}")

        if revisao["status"] == "CONCLUIDA":
            st.write(f"**Resultado:** {revisao['resultado'].title()}")
            st.write(f"**Parecer:** {revisao['justificativa']}")
            continue

        # Formulário de resposta. A key usa o id para cada pedido ter o seu.
        with st.form(f"resolver_{revisao['id']}"):
            resultado = st.radio("Decisão", ["MANTIDA", "ALTERADA"], horizontal=True,
                                 format_func=lambda r: {"MANTIDA": "Manter resultado do modelo",
                                                        "ALTERADA": "Alterar resultado"}[r])
            justificativa = st.text_area("Parecer")
            if st.form_submit_button("Registrar parecer"):
                if not justificativa.strip():
                    st.error("Escreva o parecer.")
                else:
                    try:
                        api.resolver_revisao(revisao["id"], resultado, justificativa.strip())
                        st.rerun()
                    except api.ErroApi as erro:
                        st.error(str(erro))
