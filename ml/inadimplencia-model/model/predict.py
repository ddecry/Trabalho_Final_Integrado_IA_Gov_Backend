import json
import sys
from pathlib import Path

import joblib
import pandas as pd

MODEL_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(MODEL_DIR))

from transformers import LimpezaEFeaturesCredito  # noqa: F401, E402

ARTIFACTS_DIR = MODEL_DIR / "artifacts"
PIPELINE_PATH = ARTIFACTS_DIR / "pipeline_v1.joblib"
METADATA_PATH = ARTIFACTS_DIR / "metadata.json"

AVISO_APOIO_DECISAO = (
    "Este resultado é uma estimativa estatística de apoio à decisão "
    "e não substitui a avaliação do analista de crédito."
)


def classificar_faixa_risco(probabilidade: float, faixas: dict) -> str:
    if probabilidade < faixas["BAIXO"]["max"]:
        return "BAIXO"
    if probabilidade < faixas["MEDIO"]["max"]:
        return "MEDIO"
    return "ALTO"


def explicar_fatores_cliente(dados: dict, faixa_risco: str) -> list[str]:
    """
    Traduz os sinais comportamentais do cliente em justificativas legíveis
    para exibição na tela de resultado do analista.
    """
    fatores = []
    cols_pay = ["PAY_0", "PAY_2", "PAY_3", "PAY_4", "PAY_5", "PAY_6"]
    atrasos = [dados.get(c, 0) for c in cols_pay]
    qtd_meses_atraso = sum(1 for a in atrasos if a > 0)

    if dados.get("PAY_0", 0) >= 2:
        fatores.append(f"Atraso crítico de {dados['PAY_0']} meses na fatura mais recente")
    elif dados.get("PAY_0", 0) == 1:
        fatores.append("Atraso de 1 mês na fatura mais recente")

    if qtd_meses_atraso >= 2:
        fatores.append(f"Histórico recorrente de atraso em {qtd_meses_atraso} dos últimos 6 meses")

    limite = dados.get("LIMIT_BAL", 0)
    fatura_atual = dados.get("BILL_AMT1", 0)
    if limite > 0 and (fatura_atual / limite) >= 0.80:
        pct = round((fatura_atual / limite) * 100)
        fatores.append(f"Alto comprometimento do limite de crédito ({pct}% utilizado na fatura atual)")

    total_faturado = sum(max(dados.get(f"BILL_AMT{i}", 0), 0) for i in range(1, 7))
    total_pago = sum(dados.get(f"PAY_AMT{i}", 0) for i in range(1, 7))
    if total_faturado > 0 and (total_pago / total_faturado) < 0.25:
        fatores.append("Baixa proporção de amortização em relação ao total faturado no semestre")

    if not fatores:
        if faixa_risco == "BAIXO":
            fatores.append("Pagamentos mantidos em dia nos últimos 6 meses")
            fatores.append("Uso controlado do limite de crédito concedido")
        else:
            fatores.append("Combinação de saldo devedor recorrente e padrão de pagamento recente")

    return fatores[:3]


def prever_inadimplencia(dados_cliente: dict) -> dict:
    pipeline = joblib.load(PIPELINE_PATH)
    metadata = json.loads(METADATA_PATH.read_text(encoding="utf-8"))

    df_cliente = pd.DataFrame([dados_cliente])
    probabilidade = float(pipeline.predict_proba(df_cliente)[0, 1])
    faixa = classificar_faixa_risco(probabilidade, metadata["faixas_risco"])
    fatores = explicar_fatores_cliente(dados_cliente, faixa)

    return {
        "inadimplente_previsto": bool(probabilidade >= metadata.get("limiar_decisao", 0.50)),
        "probabilidade_inadimplencia": round(probabilidade, 4),
        "faixa_risco": faixa,
        "principais_fatores": fatores,
        "versao_modelo": metadata["versao_modelo"],
        "aviso": AVISO_APOIO_DECISAO,
    }


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("Uso: python predict.py '<json_cliente>'", file=sys.stderr)
        sys.exit(1)

    entrada = json.loads(sys.argv[1])
    saida = prever_inadimplencia(entrada)
    print(json.dumps(saida, ensure_ascii=False, indent=2))