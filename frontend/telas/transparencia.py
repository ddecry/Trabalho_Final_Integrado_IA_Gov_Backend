"""Versão simplificada do model card para quem usa o sistema."""
from datetime import datetime
from zoneinfo import ZoneInfo

import streamlit as st

from servicos import api

st.header("Transparência")
st.write("Como o modelo funciona, o quanto ele acerta e onde ele pode errar.")

try:
    meta = api.dados_do_modelo()["metadata"]
except api.ErroApi as erro:
    st.error(str(erro))
    st.stop()

metricas = meta["metricas_teste"]

# Data vem como 2026-11-30T22:08:52..., mostra no formato brasileiro
# A data vem em UTC; converte para o horário de Brasília antes de mostrar
treino = datetime.fromisoformat(meta["data_treino_utc"]).astimezone(ZoneInfo("America/Sao_Paulo"))
data_treino = treino.strftime("%d/%m/%Y")


def milhar(numero):
    """Formata 23972 como 23.972."""
    return f"{numero:,}".replace(",", ".")


st.subheader("O modelo")
st.write(
    f"Versão **{meta['versao_modelo']}**, algoritmo **{meta['algoritmo']}**, "
    f"treinado em {data_treino}."
)
st.write(
    "Ele estima a chance de um cliente **não pagar a próxima fatura** do cartão, "
    "olhando o limite, alguns dados cadastrais e o histórico de pagamentos dos últimos 6 meses."
)

st.subheader("Desempenho (dados de teste)")
c1, c2, c3 = st.columns(3)
# Explicação em linguagem simples logo abaixo de cada número
c1.metric("Recall", f"{metricas['recall']:.0%}")
c1.caption("Dos clientes que realmente atrasaram, quantos o modelo identificou.")
c2.metric("Precisão", f"{metricas['precision']:.0%}")
c2.caption("Dos clientes apontados como risco, quantos realmente atrasaram.")
c3.metric("ROC-AUC", f"{metricas['roc_auc']:.2f}")
c3.caption("Capacidade geral de separar bons e maus pagadores (1 = perfeito).")

st.subheader("Faixas de risco")
NOMES_FAIXA = {"BAIXO": "Baixo", "MEDIO": "Médio", "ALTO": "Alto"}
for nome, limites in meta["faixas_risco"].items():
    st.write(f"- **{NOMES_FAIXA.get(nome, nome)}**: probabilidade de "
             f"{limites['min']:.0%} a {limites['max']:.0%}")

st.subheader("Dados usados")
st.write(
    f"Base pública *Default of Credit Card Clients* (UCI): clientes de um banco de Taiwan, "
    f"abril a setembro de 2005. Foram {milhar(meta['total_registros_treino'])} registros "
    f"para treino e {milhar(meta['total_registros_teste'])} para teste."
)

st.subheader("Limitações")
st.write(
    "- Os dados são de **2005 e de outro país**: o comportamento dos clientes hoje pode ser diferente.\n"
    "- O modelo **erra**: alguns inadimplentes não são identificados e alguns bons pagadores são marcados como risco.\n"
    "- Ele não conhece renda, outras dívidas nem o motivo de um atraso."
)

st.subheader("Uso correto")
st.write(
    "O resultado é **apoio à decisão**. Ele não deve ser usado sozinho para negar crédito, "
    "cortar limite ou cobrar um cliente. A decisão final é sempre do analista, e o cliente "
    "pode pedir revisão humana."
)
