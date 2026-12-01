import json
import numbers
from datetime import date
from pathlib import Path

# Acurácia e completude: tipo, valores válidos e limites de cada campo
REGRAS = {
    "LIMIT_BAL": {"tipo": "numero", "min": 1},
    "EDUCATION": {"tipo": "inteiro", "valores": [1, 2, 3, 4]},
    "MARRIAGE": {"tipo": "inteiro", "valores": [1, 2, 3]},
    "AGE": {"tipo": "inteiro", "min": 18, "max": 100},
}


def pay(n):
    # A base chama o mês 1 (setembro) de PAY_0; os demais seguem o número do mês
    return "PAY_0" if n == 1 else f"PAY_{n}"


for n in range(1, 7):
    REGRAS[pay(n)] = {"tipo": "inteiro", "valores": list(range(-2, 10))}
    REGRAS[f"BILL_AMT{n}"] = {"tipo": "numero"}
    REGRAS[f"PAY_AMT{n}"] = {"tipo": "numero", "min": 0}

FAIXAS_IDADE = {"limites": [18, 26, 36, 46, 56],
                "rotulos": ["18-25", "26-35", "36-45", "46-55", "56+"]}


def faixa_idade(idade):
    rotulo = None
    for limite, nome in zip(FAIXAS_IDADE["limites"], FAIXAS_IDADE["rotulos"]):
        if idade >= limite:
            rotulo = nome
    return rotulo


def validar_registro(registro):
    erros, alertas = [], []

    # Minimização (LGPD): só aceitamos os campos previstos
    for campo in registro:
        if campo not in REGRAS and campo != "DATA_REFERENCIA":
            erros.append(f"{campo}: campo não permitido")

    # Completude e acurácia
    for campo, regra in REGRAS.items():
        valor = registro.get(campo)
        if valor is None:
            if regra.get("obrigatorio", True):
                erros.append(f"{campo}: obrigatório")
            continue
        if isinstance(valor, bool) or not isinstance(valor, numbers.Real):
            erros.append(f"{campo}: deve ser numérico")
            continue
        if regra["tipo"] == "inteiro" and valor != int(valor):
            erros.append(f"{campo}: deve ser inteiro")
        if "valores" in regra and valor not in regra["valores"]:
            erros.append(f"{campo}: {valor} fora de {regra['valores']}")
        if "min" in regra and valor < regra["min"]:
            erros.append(f"{campo}: menor que {regra['min']}")
        if "max" in regra and valor > regra["max"]:
            erros.append(f"{campo}: maior que {regra['max']}")
    if erros:
        return {"valido": False, "erros": erros, "alertas": alertas}

    # Consistência (alertas: o dado é aceito, mas sinalizado)
    for n in range(1, 7):
        if registro[f"BILL_AMT{n}"] < 0:
            alertas.append(f"BILL_AMT{n}: fatura negativa (saldo credor)")
    for n in range(1, 6):
        # O pagamento do mês n quita a fatura do mês anterior (n+1)
        if (registro[pay(n)] == -1 and registro[f"PAY_AMT{n}"] == 0
                and registro[f"BILL_AMT{n + 1}"] > 0):
            alertas.append(f"{pay(n)}: 'pagou em dia' sem pagar a fatura anterior")
        # O atraso só cresce 1 mês por mês
        if registro[pay(n)] >= 2 and registro[pay(n + 1)] < registro[pay(n)] - 1:
            alertas.append(f"{pay(n)}: atraso cresceu mais de 1 mês")

    # Tempestividade: mês de referência dos dados (opcional, "AAAA-MM")
    referencia = registro.get("DATA_REFERENCIA")
    if referencia is not None:
        try:
            ano, mes = map(int, str(referencia).split("-"))
            if not 1 <= mes <= 12:
                raise ValueError
        except ValueError:
            erros.append("DATA_REFERENCIA: formato inválido (use AAAA-MM)")
        else:
            hoje = date.today()
            meses = (hoje.year - ano) * 12 + (hoje.month - mes)
            if meses < 0:
                erros.append("DATA_REFERENCIA: data no futuro")
            elif meses > 2:
                alertas.append(f"DATA_REFERENCIA: dados com {meses} meses de atraso")

    return {"valido": not erros, "erros": erros, "alertas": alertas}


def exportar_json(caminho):
    conteudo = {
        "regras": REGRAS,
        "faixas_idade": FAIXAS_IDADE,
        "alertas": [
            "BILL_AMTn < 0: fatura negativa (saldo credor)",
            "PAY_n = -1 e PAY_AMTn = 0 com BILL_AMT(n+1) > 0",
            "PAY_n >= 2 e PAY_(n+1) < PAY_n - 1: atraso cresceu mais de 1 mês",
            "DATA_REFERENCIA no futuro = erro; mais de 2 meses = alerta",
        ],
    }
    Path(caminho).parent.mkdir(parents=True, exist_ok=True)
    Path(caminho).write_text(json.dumps(conteudo, indent=2, ensure_ascii=False), encoding="utf-8")
    print("Regras exportadas em", caminho)