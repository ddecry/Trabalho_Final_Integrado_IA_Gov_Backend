import json
import sys
from datetime import datetime, timezone
from pathlib import Path

import warnings

import joblib
import numpy as np
import pandas as pd
from sklearn.compose import ColumnTransformer
from sklearn.ensemble import HistGradientBoostingClassifier, RandomForestClassifier
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    average_precision_score,
    f1_score,
    precision_score,
    recall_score,
    roc_auc_score,
)
from sklearn.model_selection import (
    RandomizedSearchCV,
    StratifiedKFold,
    cross_val_predict,
    train_test_split,
)
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OneHotEncoder, RobustScaler

warnings.filterwarnings("ignore", category=UserWarning, module="sklearn.utils.parallel")

MODEL_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(MODEL_DIR))

from transformers import LimpezaEFeaturesCredito  # noqa: E402

DATA_PATH = MODEL_DIR.parent / "data" / "dataset_inadimplencia.xls"
ARTIFACTS_DIR = MODEL_DIR / "artifacts"
MODEL_VERSION = "1.1.0"

COLUNAS_CATEGORICAS = ["EDUCATION", "MARRIAGE", "FAIXA_ETARIA"]
COLUNAS_NUMERICAS = [
    "LIMIT_BAL",
    "PAY_0", "PAY_2", "PAY_3", "PAY_4", "PAY_5", "PAY_6",
    "BILL_AMT1", "BILL_AMT2", "BILL_AMT3", "BILL_AMT4", "BILL_AMT5", "BILL_AMT6",
    "PAY_AMT1", "PAY_AMT2", "PAY_AMT3", "PAY_AMT4", "PAY_AMT5", "PAY_AMT6",
    "QTD_MESES_ATRASO", "MAX_ATRASO", "MEDIA_ATRASO", "TENDENCIA_ATRASO",
    "USO_LIMITE_RECENTE", "USO_LIMITE_MEDIO", "VARIACAO_FATURA_6M",
    "TAXA_PAGAMENTO_6M",
]


def carregar_dados() -> tuple[pd.DataFrame, pd.Series]:
    df = pd.read_excel(DATA_PATH, header=1)
    df = df.drop(columns=["ID"]).rename(columns={"default payment next month": "TARGET"})
    df = df.drop_duplicates().reset_index(drop=True)
    return df.drop(columns=["TARGET"]), df["TARGET"]


def construir_pipeline(classificador) -> Pipeline:
    preprocessador = ColumnTransformer(
        transformers=[
            ("cat", OneHotEncoder(handle_unknown="ignore", sparse_output=False), COLUNAS_CATEGORICAS),
            ("num", RobustScaler(), COLUNAS_NUMERICAS),
        ],
        remainder="drop",
    )
    return Pipeline(
        steps=[
            ("regras_lgpd_features", LimpezaEFeaturesCredito()),
            ("preprocessamento", preprocessador),
            ("classificador", classificador),
        ]
    )


def encontrar_melhor_limiar(y_true: pd.Series, y_probs: np.ndarray) -> float:
    limiares = np.arange(0.30, 0.71, 0.02)
    melhor_limiar = 0.50
    melhor_f1 = -1.0

    for limiar in limiares:
        score = f1_score(y_true, (y_probs >= limiar).astype(int))
        if score > melhor_f1:
            melhor_f1 = score
            melhor_limiar = float(round(limiar, 2))

    return melhor_limiar


def gerar_schema_entrada() -> dict:
    campos = {
        "LIMIT_BAL": {"tipo": "float", "min": 1.0, "descricao": "Limite de crédito concedido (NT$)"},
        "EDUCATION": {"tipo": "int", "valores_permitidos": [1, 2, 3, 4], "descricao": "1=Pós, 2=Universidade, 3=Ensino Médio, 4=Outros"},
        "MARRIAGE": {"tipo": "int", "valores_permitidos": [1, 2, 3], "descricao": "1=Casado, 2=Solteiro, 3=Outros"},
        "AGE": {"tipo": "int", "min": 18, "max": 100, "descricao": "Idade em anos (convertida em faixa etária pela pipeline)"},
    }
    for col in ["PAY_0", "PAY_2", "PAY_3", "PAY_4", "PAY_5", "PAY_6"]:
        campos[col] = {
            "tipo": "int",
            "min": -2,
            "max": 9,
            "descricao": "Status pagamento (-2=sem consumo, -1=em dia, 0=rotativo, 1..9=meses atraso)",
        }
    for i in range(1, 7):
        campos[f"BILL_AMT{i}"] = {"tipo": "float", "descricao": f"Valor da fatura no mês -{i}"}
        campos[f"PAY_AMT{i}"] = {"tipo": "float", "min": 0.0, "descricao": f"Valor pago no mês -{i}"}

    return {
        "versao_schema": MODEL_VERSION,
        "atributos_removidos_lgpd": ["ID", "SEX"],
        "atributos_generalizados_lgpd": {"AGE": "FAIXA_ETARIA"},
        "campos_obrigatorios": campos,
    }


def main():
    ARTIFACTS_DIR.mkdir(parents=True, exist_ok=True)
    X, y = carregar_dados()

    X_train, X_test, y_train, y_test = train_test_split(
        X, y, test_size=0.20, stratify=y, random_state=42
    )

    cv = StratifiedKFold(n_splits=5, shuffle=True, random_state=42)

    espacos_busca = {
        "LogisticRegression": (
            LogisticRegression(class_weight="balanced", max_iter=1000, random_state=42),
            {"classificador__C": [0.01, 0.1, 1.0, 10.0]},
            4,
        ),
        "RandomForest": (
            RandomForestClassifier(class_weight="balanced", random_state=42, n_jobs=-1),
            {
                "classificador__n_estimators": [200, 300],
                "classificador__max_depth": [8, 10, 12],
                "classificador__min_samples_leaf": [5, 10, 20],
                "classificador__max_features": ["sqrt", 0.3],
            },
            10,
        ),
        "HistGradientBoosting": (
            HistGradientBoostingClassifier(class_weight="balanced", random_state=42),
            {
                "classificador__learning_rate": [0.03, 0.05, 0.08],
                "classificador__max_leaf_nodes": [15, 31, 45],
                "classificador__min_samples_leaf": [20, 40, 60],
                "classificador__l2_regularization": [0.1, 1.0, 5.0],
            },
            10,
        ),
    }

    melhores_modelos = {}
    resultados_cv = {}

    print("=== Otimização de Hiperparâmetros (5-Folds Estratificados) ===")
    for nome, (estimador, grid, n_iter) in espacos_busca.items():
        pipe = construir_pipeline(estimador)
        busca = RandomizedSearchCV(
            pipe,
            param_distributions=grid,
            n_iter=n_iter,
            scoring="roc_auc",
            cv=cv,
            random_state=42,
            n_jobs=-1,
        )
        busca.fit(X_train, y_train)
        melhores_modelos[nome] = busca.best_estimator_
        resultados_cv[nome] = {
            "melhor_roc_auc_cv": round(float(busca.best_score_), 4),
            "melhores_parametros": {
                k.replace("classificador__", ""): v for k, v in busca.best_params_.items()
            },
        }
        print(f"{nome}: ROC-AUC CV = {resultados_cv[nome]['melhor_roc_auc_cv']} | Params = {resultados_cv[nome]['melhores_parametros']}")

    melhor_nome = max(resultados_cv, key=lambda k: resultados_cv[k]["melhor_roc_auc_cv"])
    pipeline_final = melhores_modelos[melhor_nome]
    print(f"\nModelo campeão: {melhor_nome}")

    # Calibra o limiar de classificação usando previsões fora do fold no treino (sem vazar o teste)
    probs_oof = cross_val_predict(
        pipeline_final, X_train, y_train, cv=cv, method="predict_proba", n_jobs=-1
    )[:, 1]
    limiar_otimo = encontrar_melhor_limiar(y_train, probs_oof)

    # Avaliação final no conjunto de teste
    y_prob_test = pipeline_final.predict_proba(X_test)[:, 1]
    y_pred_test = (y_prob_test >= limiar_otimo).astype(int)

    metricas_teste = {
        "roc_auc": round(float(roc_auc_score(y_test, y_prob_test)), 4),
        "pr_auc": round(float(average_precision_score(y_test, y_prob_test)), 4),
        "f1_score": round(float(f1_score(y_test, y_pred_test)), 4),
        "recall": round(float(recall_score(y_test, y_pred_test)), 4),
        "precision": round(float(precision_score(y_test, y_pred_test)), 4),
        "limiar_aplicado": limiar_otimo,
    }
    print(f"Métricas no conjunto de teste (limiar {limiar_otimo}): {metricas_teste}")

    joblib.dump(pipeline_final, ARTIFACTS_DIR / "pipeline_v1.joblib")

    metadata = {
        "versao_modelo": MODEL_VERSION,
        "algoritmo": melhor_nome,
        "hiperparametros": resultados_cv[melhor_nome]["melhores_parametros"],
        "limiar_decisao": limiar_otimo,
        "data_treino_utc": datetime.now(timezone.utc).isoformat(),
        "total_registros_treino": len(X_train),
        "total_registros_teste": len(X_test),
        "faixas_risco": {
            "BAIXO": {"min": 0.0, "max": 0.35},
            "MEDIO": {"min": 0.35, "max": 0.65},
            "ALTO": {"min": 0.65, "max": 1.0},
        },
        "metricas_cv": resultados_cv,
        "metricas_teste": metricas_teste,
    }
    (ARTIFACTS_DIR / "metadata.json").write_text(
        json.dumps(metadata, indent=2, ensure_ascii=False), encoding="utf-8"
    )
    (ARTIFACTS_DIR / "schema.json").write_text(
        json.dumps(gerar_schema_entrada(), indent=2, ensure_ascii=False), encoding="utf-8"
    )
    print(f"\nArtefatos v{MODEL_VERSION} salvos em: {ARTIFACTS_DIR}")


if __name__ == "__main__":
    main()