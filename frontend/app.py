"""Front-end do sistema de risco de inadimplência.

Para rodar:  streamlit run frontend/app.py
"""
import streamlit as st

from config import MODO_SEM_BACKEND
from telas import login

st.set_page_config(page_title="Risco de Inadimplência", page_icon="💳")

# Sem token na sessão = usuário ainda não entrou
if "token" not in st.session_state:
    login.mostrar()
    st.stop()

# Telas que todo mundo logado pode ver
paginas = [
    st.Page("telas/nova_analise.py", title="Nova análise", default=True),
    st.Page("telas/transparencia.py", title="Transparência"),
    st.Page("telas/privacidade.py", title="Privacidade"),
]

# Auditoria e revisões só aparecem para gestor.
# Obs.: isso só esconde o menu, quem bloqueia de verdade é o back-end.
if st.session_state["perfil"] == "GESTOR":
    paginas[1:1] = [
        st.Page("telas/auditoria.py", title="Auditoria"),
        st.Page("telas/revisoes.py", title="Revisões"),
    ]
else:
    # O analista vê só o próprio histórico
    paginas.insert(1, st.Page("telas/auditoria.py", title="Minhas predições"))

with st.sidebar:
    st.write(f"**{st.session_state['email']}**")
    st.caption(f"Perfil: {st.session_state['perfil'].title()}")
    if MODO_SEM_BACKEND:
        st.warning("Modo sem back-end: dados só desta sessão.")
    if st.button("Sair"):
        # No modo sem back-end o histórico vive na sessão; guarda ele para
        # dar pra trocar de usuário (analista -> gestor) na demonstração.
        historico = st.session_state.get("historico_demo")
        st.session_state.clear()
        if historico:
            st.session_state["historico_demo"] = historico
        st.rerun()

st.navigation(paginas).run()
