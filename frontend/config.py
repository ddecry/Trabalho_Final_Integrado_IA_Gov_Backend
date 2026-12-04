"""Configurações do front-end.

Os endereços podem ser trocados por variável de ambiente, assim não
precisa mexer no código quando for rodar em outra máquina ou publicar.
"""
import os

# API Java (login, análises, histórico e auditoria)
BACKEND_URL = os.getenv("BACKEND_URL", "http://localhost:8080")

# API Python do modelo (usada direto só no modo sem back-end e na tela de transparência)
MODELO_URL = os.getenv("MODELO_URL", "http://localhost:8000")

# Enquanto o back-end Java não estiver pronto, dá pra rodar com MODO_SEM_BACKEND=true.
# Nesse modo o login é simulado e o histórico fica só na sessão do navegador.
# Serve apenas para testar as telas e gravar a demonstração.
MODO_SEM_BACKEND = os.getenv("MODO_SEM_BACKEND", "false").lower() == "true"

# Tempo máximo esperando resposta das APIs (segundos).
TIMEOUT = 90  # o Render gratuito "dorme" e a primeira chamada demora
