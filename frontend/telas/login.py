"""Tela de login (e-mail e senha)."""
import streamlit as st

from config import MODO_SEM_BACKEND
from servicos import api


def mostrar():
    st.title("Risco de Inadimplência")
    st.write("Sistema de apoio à decisão para a equipe de crédito e cobrança.")

    with st.form("login"):
        email = st.text_input("E-mail")
        senha = st.text_input("Senha", type="password")
        entrar = st.form_submit_button("Entrar")

    if MODO_SEM_BACKEND:
        st.caption("Teste: analista@teste.com ou gestor@teste.com, senha 123456")

    if not entrar:
        return

    if not email or not senha:
        st.error("Preencha e-mail e senha.")
        return

    try:
        resposta = api.login(email.strip(), senha)
    except api.ErroApi as erro:
        st.error(str(erro))
        return

    # O back-end devolve só token e perfil; o e-mail fica guardado para mostrar no menu
    st.session_state["token"] = resposta["token"]
    st.session_state["perfil"] = resposta["perfil"]
    st.session_state["email"] = email.strip()
    st.rerun()
