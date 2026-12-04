"""Análise de erros do modelo (item extra 8 do enunciado).

Usa o mesmo conjunto de teste do train.py (mesma divisão e random_state)
e mostra em quais grupos de clientes o modelo mais erra.

Para rodar (depois do train.py):  python ml/inadimplencia-model/model/analise_erros.py
"""
import json
import sys
from pathlib import Path

import joblib
import pandas as pd
from sklearn.model_selection import train_test_split

MODEL_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(MODEL_DIR))

from train import ARTIFACTS_DIR, REPORTS_DIR, carregar_dados  # noqa: E402


def situacao_setembro(pay_0):
    if pay_0 <= -1:
        return "em dia / sem consumo"
    if pay_0 == 0:
        return "rotativo (pagou parte)"
    if pay_0 == 1:
        return "1 mês de atraso"
    return "2+ meses de atraso"


def taxas_por_grupo(teste: pd.DataFrame, coluna: str) -> pd.DataFrame:
    """Para cada grupo: quantos clientes, % de inadimplentes reais,
    % de inadimplentes que o modelo deixou passar (FN) e % de bons
    pagadores apontados à toa (FP)."""
    linhas = []
    for grupo, df in teste.groupby(coluna, observed=True):
        reais = df[df["real"] == 1]
        bons = df[df["real"] == 0]
        linhas.append({
            "dimensao": coluna,
            "grupo": str(grupo),
            "clientes": len(df),
            "pct_inadimplentes": round(100 * df["real"].mean(), 1),
            "pct_falso_negativo": round(100 * (reais["previsto"] == 0).mean(), 1) if len(reais) else None,
            "pct_falso_positivo": round(100 * (bons["previsto"] == 1).mean(), 1) if len(bons) else None,
        })
    return pd.DataFrame(linhas)


def main():
    X, y = carregar_dados()
    _, X_test, _, y_test = train_test_split(X, y, test_size=0.20, stratify=y, random_state=42)

    pipeline = joblib.load(ARTIFACTS_DIR / "pipeline_v1.joblib")
    limiar = json.loads((ARTIFACTS_DIR / "metadata.json").read_text(encoding="utf-8"))["limiar_decisao"]

    teste = X_test.copy()
    teste["real"] = y_test.values
    teste["previsto"] = (pipeline.predict_proba(X_test)[:, 1] >= limiar).astype(int)

    # Grupos para olhar o erro
    teste["situacao_set"] = teste["PAY_0"].apply(situacao_setembro)
    teste["faixa_limite"] = pd.qcut(teste["LIMIT_BAL"], 4, labels=["até 50 mil", "50-140 mil", "140-240 mil", "acima de 240 mil"])
    teste["faixa_etaria"] = pd.cut(teste["AGE"], [17, 25, 35, 45, 55, 120], labels=["18-25", "26-35", "36-45", "46-55", "56+"])
    teste["sexo (só para medir viés)"] = teste["SEX"].map({1: "masculino", 2: "feminino"})

    relatorio = pd.concat([
        taxas_por_grupo(teste, coluna)
        for coluna in ["situacao_set", "faixa_limite", "faixa_etaria", "sexo (só para medir viés)"]
    ])
    REPORTS_DIR.mkdir(exist_ok=True)
    relatorio.to_csv(REPORTS_DIR / "analise_erros.csv", index=False)
    print(relatorio.to_string(index=False))


if __name__ == "__main__":
    main()
