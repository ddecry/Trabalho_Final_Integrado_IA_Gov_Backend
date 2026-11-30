import json
import sys
from datetime import datetime, timezone
from pathlib import Path

import joblib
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
from sklearn.model_selection import StratifiedKFold, cross_validate, train_test_split
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OneHotEncoder, RobustScaler

# Garante que 'transformers.py' seja encontrado independente do diretório de execução
MODEL_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(MODEL_DIR))

from transformers import LimpezaEFeaturesCredito  # noqa: E402

DATA_PATH = MODEL_DIR.parent / "data" / "dataset_inadimplencia.xls"
ARTIFACTS_DIR = MODEL_DIR / "artifacts"
MODEL_VERSION = "1.0.0"

COLUNAS_CATEGORICAS = ["EDUCATION", "MARRIAGE", "FAIXA_ETARIA"]
COLUNAS_NUMERICAS = [
    "LIMIT_BAL",
    "PAY_0", "PAY_2", "PAY_3", "PAY_4", "PAY_5", "PAY_6",
    "BILL_AMT1", "BILL_AMT2", "BILL_AMT3", "BILL_AMT4", "BILL_AMT5", "BILL_AMT6",
    "PAY_AMT1", "PAY_AMT2", "PAY_AMT3", "PAY_AMT4", "PAY_AMT5", "PAY_AMT6",
    "QTD_MESES_ATRASO", "MAX_ATRASO", "MEDIA_ATRASO",
    "USO_LIMITE_RECENTE", "TAXA_PAGAMENTO_6M",
]


def carregar_dados() -> tuple[pd.DataFrame, pd.Series]:
    df = pd.read_excel(DATA_PATH, header=1)
    df = df.drop(columns=["ID"]).rename(columns={"default payment next month": "TARGET"})
    df = df.drop_duplicates().reset_index(drop=True)

    X = df.drop(columns=["TARGET"])
    y = df["TARGET"]
    return X, y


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
        campos[f"BILL_AMT{i}"] = {"tipo": "float", "descricao": f"Valor da fatura no mês -{i} (permite negativo se houve crédito)"}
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

    candidatos = {
        "LogisticRegression": LogisticRegression(
            class_weight="balanced", max_iter=1000, random_state=42
        ),
        "RandomForest": RandomForestClassifier(
            n_estimators=200, max_depth=10, class_weight="balanced", random_state=42, n_jobs=-1
        ),
        "HistGradientBoosting": HistGradientBoostingClassifier(
            max_depth=6, class_weight="balanced", random_state=42
        ),
    }

    cv = StratifiedKFold(n_splits=5, shuffle=True, random_state=42)
    resultados_cv = {}

    print("=== Cross Validation (5-Folds Estratificados) ===")
    for nome, modelo in candidatos.items():
        pipe = construir_pipeline(modelo)
        scores = cross_validate(
            pipe,
            X_train,
            y_train,
            cv=cv,
            scoring=["roc_auc", "f1", "recall", "precision"],
            n_jobs=-1,
        )
        resultados_cv[nome] = {
            "roc_auc": round(float(scores["test_roc_auc"].mean()), 4),
            "f1": round(float(scores["test_f1"].mean()), 4),
            "recall": round(float(scores["test_recall"].mean()), 4),
            "precision": round(float(scores["test_precision"].mean()), 4),
        }
        print(f"{nome}: {resultados_cv[nome]}")

    melhor_nome = max(resultados_cv, key=lambda k: resultados_cv[k]["roc_auc"])
    print(f"\nModelo selecionado: {melhor_nome}")

    pipeline_final = construir_pipeline(candidatos[melhor_nome])
    pipeline_final.fit(X_train, y_train)

    y_prob = pipeline_final.predict_proba(X_test)[:, 1]
    y_pred = (y_prob >= 0.50).astype(int)

    metricas_teste = {
        "roc_auc": round(float(roc_auc_score(y_test, y_prob)), 4),
        "pr_auc": round(float(average_precision_score(y_test, y_prob)), 4),
        "f1_score": round(float(f1_score(y_test, y_pred)), 4),
        "recall": round(float(recall_score(y_test, y_pred)), 4),
        "precision": round(float(precision_score(y_test, y_pred)), 4),
    }
    print(f"Métricas no conjunto de teste: {metricas_teste}")

    # Salva artefatos
    joblib.dump(pipeline_final, ARTIFACTS_DIR / "pipeline_v1.joblib")

    metadata = {
        "versao_modelo": MODEL_VERSION,
        "algoritmo": melhor_nome,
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
    print(f"\nArtefatos salvos com sucesso em: {ARTIFACTS_DIR}")


if __name__ == "__main__":
    main()