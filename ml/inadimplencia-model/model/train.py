import json
import sys
from datetime import datetime, timezone
from pathlib import Path

import warnings

import joblib
import numpy as np
import pandas as pd
from sklearn.compose import ColumnTransformer
from sklearn.dummy import DummyClassifier
from sklearn.ensemble import HistGradientBoostingClassifier, RandomForestClassifier
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    average_precision_score,
    confusion_matrix,
    f1_score,
    precision_score,
    recall_score,
    roc_auc_score,
)
from sklearn.inspection import permutation_importance
from sklearn.model_selection import (
    RandomizedSearchCV,
    StratifiedKFold,
    cross_val_predict,
    cross_validate,
    train_test_split,
)
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OneHotEncoder, RobustScaler

warnings.filterwarnings("ignore", category=UserWarning, module="sklearn.utils.parallel")

MODEL_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(MODEL_DIR))

sys.path.insert(0, str(MODEL_DIR.parent / "src"))

from download import baixar  # noqa: E402
from transformers import LimpezaEFeaturesCredito  # noqa: E402

ARTIFACTS_DIR = MODEL_DIR / "artifacts"
REPORTS_DIR = MODEL_DIR.parent / "reports"
MODEL_VERSION = "1.2.0"

# Erro mais caro para o analista: o falso negativo (cliente que vai atrasar
# e o modelo diz que não). Por isso a métrica principal é o recall e o limiar
# é escolhido para pegar pelo menos 70% dos inadimplentes.
RECALL_ALVO = 0.70
# A partir daqui a faixa é ALTO. Abaixo do limiar de decisão é BAIXO.
INICIO_FAIXA_ALTO = 0.65

# Colunas que saem antes do treino e o motivo (vazamento de dados / LGPD).
# Todas as outras são de meses ANTERIORES à fatura prevista, então estariam
# disponíveis no momento da decisão.
COLUNAS_REMOVIDAS = {
    "ID": "Identificador da linha, não tem relação com o risco e identifica o cliente.",
    "SEX": "Dado pessoal que pode gerar discriminação (LGPD, art. 6º, IX).",
    "default payment next month": "É o próprio alvo (o que o modelo tenta prever).",
    "AGE": "Não sai: vira FAIXA_ETARIA (generalização, LGPD).",
}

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
    # baixar() confere o hash do arquivo da UCI (e baixa se não existir)
    df = pd.read_excel(baixar(), header=1)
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


def encontrar_limiar_por_recall(y_true: pd.Series, y_probs: np.ndarray) -> float:
    """Maior limiar que ainda pega pelo menos RECALL_ALVO dos inadimplentes.

    Quanto maior o limiar, menos alarmes falsos. Então subimos o limiar
    enquanto o recall continuar acima do alvo.
    """
    melhor_limiar = 0.20
    for limiar in np.arange(0.20, 0.71, 0.01):
        recall = recall_score(y_true, (y_probs >= limiar).astype(int))
        if recall >= RECALL_ALVO:
            melhor_limiar = float(round(limiar, 2))
    return melhor_limiar


def importancia_global(pipeline, X_test, y_test) -> list[dict]:
    """Importância por permutação: embaralha uma coluna de cada vez e mede
    quanto o ROC-AUC cai. Como o pipeline recebe os dados originais, a
    importância já sai por coluna original (PAY_0, LIMIT_BAL...)."""
    colunas = [c for c in X_test.columns if c not in ("ID", "SEX")]
    resultado = permutation_importance(
        pipeline, X_test[colunas], y_test, scoring="roc_auc",
        n_repeats=5, random_state=42, n_jobs=-1,
    )
    tabela = [
        {"atributo": col, "queda_roc_auc": round(float(media), 4), "desvio": round(float(desvio), 4)}
        for col, media, desvio in zip(colunas, resultado.importances_mean, resultado.importances_std)
    ]
    return sorted(tabela, key=lambda linha: linha["queda_roc_auc"], reverse=True)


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

    # Baseline: chuta sempre a classe mais comum. Qualquer modelo útil tem
    # que ganhar dele com folga.
    dummy = cross_validate(
        construir_pipeline(DummyClassifier(strategy="most_frequent")),
        X_train, y_train, cv=cv, scoring=["roc_auc", "recall"],
    )
    resultados_cv["Dummy (baseline)"] = {
        "melhor_roc_auc_cv": round(float(dummy["test_roc_auc"].mean()), 4),
        "recall_cv": round(float(dummy["test_recall"].mean()), 4),
        "melhores_parametros": {"strategy": "most_frequent"},
    }
    print(f"Dummy (baseline): ROC-AUC CV = {resultados_cv['Dummy (baseline)']['melhor_roc_auc_cv']}")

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

    melhor_nome = max(melhores_modelos, key=lambda k: resultados_cv[k]["melhor_roc_auc_cv"])
    pipeline_final = melhores_modelos[melhor_nome]
    print(f"\nModelo campeão: {melhor_nome}")

    # Calibra o limiar de classificação usando previsões fora do fold no treino (sem vazar o teste)
    probs_oof = cross_val_predict(
        pipeline_final, X_train, y_train, cv=cv, method="predict_proba", n_jobs=-1
    )[:, 1]
    limiar_otimo = encontrar_limiar_por_recall(y_train, probs_oof)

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

    # Matriz de confusão no teste, para discutir os erros no model card
    vn, fp, fn, vp = confusion_matrix(y_test, y_pred_test).ravel()
    matriz = {"verdadeiro_negativo": int(vn), "falso_positivo": int(fp),
              "falso_negativo": int(fn), "verdadeiro_positivo": int(vp)}
    print("Matriz de confusão:", matriz)

    print("Calculando importância global (permutação)...")
    importancias = importancia_global(pipeline_final, X_test, y_test)
    REPORTS_DIR.mkdir(exist_ok=True)
    pd.DataFrame(importancias).to_csv(REPORTS_DIR / "importancia_global.csv", index=False)
    for linha in importancias[:8]:
        print(f"  {linha['atributo']:<10} {linha['queda_roc_auc']}")

    joblib.dump(pipeline_final, ARTIFACTS_DIR / "pipeline_v1.joblib")

    metadata = {
        "versao_modelo": MODEL_VERSION,
        "algoritmo": melhor_nome,
        "hiperparametros": resultados_cv[melhor_nome]["melhores_parametros"],
        "limiar_decisao": limiar_otimo,
        "data_treino_utc": datetime.now(timezone.utc).isoformat(),
        "total_registros_treino": len(X_train),
        "total_registros_teste": len(X_test),
        "metrica_principal": "recall",
        "recall_alvo": RECALL_ALVO,
        # BAIXO fica abaixo do limiar: o modelo não aponta risco
        "faixas_risco": {
            "BAIXO": {"min": 0.0, "max": limiar_otimo},
            "MEDIO": {"min": limiar_otimo, "max": INICIO_FAIXA_ALTO},
            "ALTO": {"min": INICIO_FAIXA_ALTO, "max": 1.0},
        },
        "colunas_removidas": COLUNAS_REMOVIDAS,
        "metricas_cv": resultados_cv,
        "metricas_teste": metricas_teste,
        "matriz_confusao_teste": matriz,
        "importancia_global": importancias,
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