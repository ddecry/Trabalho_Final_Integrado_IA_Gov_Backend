import json
import sys
from functools import lru_cache
from pathlib import Path
from typing import Literal

import joblib
import pandas as pd
from fastapi import FastAPI
from pydantic import BaseModel, ConfigDict, Field

MODEL_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(MODEL_DIR))

from predict import (  # noqa: E402
    AVISO_APOIO_DECISAO,
    classificar_faixa_risco,
    explicar_fatores_cliente,
)
from transformers import LimpezaEFeaturesCredito  # noqa: F401, E402

ARTIFACTS_DIR = MODEL_DIR / "artifacts"
PIPELINE_PATH = ARTIFACTS_DIR / "pipeline_v1.joblib"
METADATA_PATH = ARTIFACTS_DIR / "metadata.json"
SCHEMA_PATH = ARTIFACTS_DIR / "schema.json"


@lru_cache(maxsize=1)
def carregar_artefatos():
    pipeline = joblib.load(PIPELINE_PATH)
    metadata = json.loads(METADATA_PATH.read_text(encoding="utf-8"))
    schema = json.loads(SCHEMA_PATH.read_text(encoding="utf-8"))
    return pipeline, metadata, schema


class ClienteInput(BaseModel):
    # Bloqueia campos extras (como SEX ou ID) em conformidade com a LGPD
    model_config = ConfigDict(extra="forbid")

    LIMIT_BAL: float = Field(..., gt=0, description="Limite de crédito concedido (NT$)")
    EDUCATION: Literal[1, 2, 3, 4] = Field(..., description="1=Pós, 2=Universidade, 3=Ensino Médio, 4=Outros")
    MARRIAGE: Literal[1, 2, 3] = Field(..., description="1=Casado, 2=Solteiro, 3=Outros")
    AGE: int = Field(..., ge=18, le=100, description="Idade em anos (generalizada pela pipeline)")

    PAY_0: int = Field(..., ge=-2, le=9)
    PAY_2: int = Field(..., ge=-2, le=9)
    PAY_3: int = Field(..., ge=-2, le=9)
    PAY_4: int = Field(..., ge=-2, le=9)
    PAY_5: int = Field(..., ge=-2, le=9)
    PAY_6: int = Field(..., ge=-2, le=9)

    BILL_AMT1: float
    BILL_AMT2: float
    BILL_AMT3: float
    BILL_AMT4: float
    BILL_AMT5: float
    BILL_AMT6: float

    PAY_AMT1: float = Field(..., ge=0)
    PAY_AMT2: float = Field(..., ge=0)
    PAY_AMT3: float = Field(..., ge=0)
    PAY_AMT4: float = Field(..., ge=0)
    PAY_AMT5: float = Field(..., ge=0)
    PAY_AMT6: float = Field(..., ge=0)


class PredicaoOutput(BaseModel):
    inadimplente_previsto: bool
    probabilidade_inadimplencia: float
    faixa_risco: Literal["BAIXO", "MEDIO", "ALTO"]
    principais_fatores: list[str]
    versao_modelo: str
    aviso: str


app = FastAPI(
    title="API de Risco de Inadimplência (Variante A)",
    description="Serviço de inferência estatística com tratamento LGPD para integração com o back-end Java.",
    version="1.2.0",
)


@app.get("/health")
def health_check():
    _, metadata, _ = carregar_artefatos()
    return {
        "status": "ok",
        "versao_modelo": metadata["versao_modelo"],
        "algoritmo": metadata["algoritmo"],
    }


@app.get("/metadata")
def obter_metadados():
    _, metadata, schema = carregar_artefatos()
    return {"metadata": metadata, "schema": schema}


@app.post("/predict", response_model=PredicaoOutput)
def prever(cliente: ClienteInput):
    pipeline, metadata, _ = carregar_artefatos()
    dados = cliente.model_dump()

    df_cliente = pd.DataFrame([dados])
    probabilidade = float(pipeline.predict_proba(df_cliente)[0, 1])
    limiar = metadata.get("limiar_decisao", 0.50)
    faixa = classificar_faixa_risco(probabilidade, metadata["faixas_risco"])
    fatores = explicar_fatores_cliente(dados, faixa)

    return PredicaoOutput(
        inadimplente_previsto=bool(probabilidade >= limiar),
        probabilidade_inadimplencia=round(probabilidade, 4),
        faixa_risco=faixa,
        principais_fatores=fatores,
        versao_modelo=metadata["versao_modelo"],
        aviso=AVISO_APOIO_DECISAO,
    )