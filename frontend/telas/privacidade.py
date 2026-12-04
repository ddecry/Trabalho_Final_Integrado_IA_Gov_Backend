"""Aviso de privacidade (texto baseado em docs/governanca)."""
import streamlit as st

st.header("Privacidade")

st.subheader("Quais dados o sistema usa")
st.write(
    "- Limite de crédito, escolaridade, estado civil e idade (usada em faixas, não o valor exato)\n"
    "- Situação de pagamento, valor da fatura e valor pago nos últimos 6 meses\n"
    "- Do usuário do sistema: nome, e-mail e perfil de acesso"
)
st.write(
    "**Não são coletados** sexo, nome do cliente, CPF ou qualquer identificador direto. "
    "O sexo foi retirado do modelo para evitar discriminação."
)

st.subheader("Para quê")
st.write(
    "Somente para estimar o risco de inadimplência e apoiar a equipe de crédito "
    "a oferecer renegociação antes do atraso (princípio da finalidade, LGPD art. 6º)."
)

st.subheader("Por quanto tempo")
st.write(
    "O histórico de predições é guardado por **5 anos** e depois anonimizado. "
    "É o prazo máximo para informação negativa de crédito (CDC, art. 43)."
)

st.subheader("Quem acessa")
st.write(
    "- **Operador (analista):** faz análises e vê as próprias predições\n"
    "- **Gestor/auditor:** vê o histórico de todos e os pedidos de revisão\n"
    "- **TI:** mantém o banco de dados, sem uso dos dados para outros fins"
)

st.subheader("Seus direitos")
st.write(
    "O cliente pode pedir a **revisão humana** de qualquer resultado do modelo (LGPD, art. 20). "
    "O pedido fica registrado e é analisado pelo gestor."
)
