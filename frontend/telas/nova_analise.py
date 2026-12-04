"""Formulário com os dados do cliente e resultado da predição."""
import streamlit as st

from servicos import api

# Opções dos campos, iguais ao dicionário de dados (docs/governanca/catalogo_dados.md)
ESCOLARIDADE = {1: "Pós-graduação", 2: "Universidade", 3: "Ensino médio", 4: "Outros"}
ESTADO_CIVIL = {1: "Casado(a)", 2: "Solteiro(a)", 3: "Outros"}
SITUACAO_PAGAMENTO = {
    -2: "Sem consumo",
    -1: "Pago em dia",
    0: "Pagou o mínimo (rotativo)",
    **{n: f"{n} {'mês' if n == 1 else 'meses'} de atraso" for n in range(1, 10)},
}

# Na base, o mês 1 é setembro/2005 e o mês 6 é abril/2005.
# PAY_1 não existe na base original, por isso a lista pula do 0 para o 2.
MESES = ["Setembro", "Agosto", "Julho", "Junho", "Maio", "Abril"]
CAMPOS_SITUACAO = ["PAY_0", "PAY_2", "PAY_3", "PAY_4", "PAY_5", "PAY_6"]

TEXTO_FAIXA = {
    "BAIXO": ":green[Risco BAIXO] de não pagar a próxima fatura",
    "MEDIO": ":orange[Risco MÉDIO] de não pagar a próxima fatura",
    "ALTO": ":red[Risco ALTO] de não pagar a próxima fatura",
}

st.header("Nova análise de cliente")
st.write("Preencha os dados do cliente. Sexo e identificação não são pedidos (LGPD).")

with st.form("dados_cliente"):
    # O back-end pede um título para a análise. Não colocar nome nem CPF do cliente.
    titulo = st.text_input("Referência da análise", value="Análise de crédito", max_chars=120,
                           help="Use um código interno, sem nome ou documento do cliente.")

    st.subheader("Cadastro")
    col1, col2 = st.columns(2)
    limite = col1.number_input("Limite de crédito (NT$)", min_value=1.0, value=50000.0, step=1000.0)
    idade = col2.number_input("Idade", min_value=18, max_value=100, value=30)
    escolaridade = col1.selectbox("Escolaridade", ESCOLARIDADE,
                                  format_func=ESCOLARIDADE.get)
    estado_civil = col2.selectbox("Estado civil", ESTADO_CIVIL,
                                  format_func=ESTADO_CIVIL.get)

    st.subheader("Últimos 6 meses")
    st.caption("Do mês mais recente (setembro) para o mais antigo (abril).")

    situacoes, faturas, pagamentos = [], [], []
    for i, mes in enumerate(MESES):
        col_mes, col_sit, col_fat, col_pag = st.columns([1, 2, 1.5, 1.5])
        col_mes.write(f"**{mes}**")
        # label_visibility="collapsed" evita repetir o título em toda linha
        situacoes.append(col_sit.selectbox(
            "Situação", SITUACAO_PAGAMENTO, index=1, key=f"sit{i}",
            format_func=SITUACAO_PAGAMENTO.get,
            label_visibility="visible" if i == 0 else "collapsed"))
        faturas.append(col_fat.number_input(
            "Valor da fatura", value=0.0, step=100.0, key=f"fat{i}",
            label_visibility="visible" if i == 0 else "collapsed"))
        pagamentos.append(col_pag.number_input(
            "Valor pago", min_value=0.0, value=0.0, step=100.0, key=f"pag{i}",
            label_visibility="visible" if i == 0 else "collapsed"))

    enviar = st.form_submit_button("Analisar risco")

if enviar:
    # Monta o JSON com os mesmos nomes de campo que o modelo espera
    dados = {
        "LIMIT_BAL": limite,
        "EDUCATION": escolaridade,
        "MARRIAGE": estado_civil,
        "AGE": int(idade),
        **dict(zip(CAMPOS_SITUACAO, situacoes)),
        **{f"BILL_AMT{i + 1}": valor for i, valor in enumerate(faturas)},
        **{f"PAY_AMT{i + 1}": valor for i, valor in enumerate(pagamentos)},
    }
    if not titulo.strip():
        st.error("Informe a referência da análise.")
        st.stop()
    try:
        with st.spinner("Calculando..."):
            st.session_state["ultima_predicao"] = api.nova_predicao(titulo.strip(), dados)
    except api.ErroApi as erro:
        st.error(str(erro))

# O resultado fica salvo na sessão para não sumir quando clicar no botão de revisão
resultado = st.session_state.get("ultima_predicao")
if resultado:
    st.divider()
    st.subheader("Resultado")
    st.markdown(f"### {TEXTO_FAIXA[resultado['faixaRisco']]}")
    st.write(f"Probabilidade estimada: **{resultado['probabilidade']:.0%}**")

    st.write("**Principais fatores:**")
    for fator in resultado["principaisFatores"]:
        st.write(f"- {fator}")

    # Alertas de qualidade dos dados que o back-end encontrou (não impedem a predição)
    for alerta in resultado.get("alertas") or []:
        st.warning(alerta)

    st.info(resultado["aviso"])
    st.caption(f"Versão do modelo: {resultado['versaoModelo']}")

    # Revisão humana (LGPD, art. 20)
    if resultado.get("revisao"):
        st.success("Revisão humana solicitada. O gestor tem até 15 dias para responder.")
    else:
        with st.expander("Discorda do resultado? Solicitar revisão humana"):
            motivo = st.text_area("Motivo da revisão")
            if st.button("Solicitar revisão humana"):
                if not motivo.strip():
                    st.error("Explique o motivo da revisão.")
                    st.stop()
                try:
                    resultado["revisao"] = api.solicitar_revisao(resultado["id"], motivo.strip())
                    st.rerun()
                except api.ErroApi as erro:
                    st.error(str(erro))
