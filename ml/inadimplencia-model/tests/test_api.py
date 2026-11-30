import sys
from pathlib import Path

from fastapi.testclient import TestClient

MODEL_DIR = Path(__file__).resolve().parents[1] / "model"
sys.path.insert(0, str(MODEL_DIR))

from api import app  # type: ignore

client = TestClient(app)

CLIENTE_BASE = {
    "LIMIT_BAL": 50000,
    "EDUCATION": 2,
    "MARRIAGE": 1,
    "AGE": 34,
    "PAY_0": -1,
    "PAY_2": -1,
    "PAY_3": -1,
    "PAY_4": -1,
    "PAY_5": -1,
    "PAY_6": -1,
    "BILL_AMT1": 4000,
    "BILL_AMT2": 3500,
    "BILL_AMT3": 3000,
    "BILL_AMT4": 2500,
    "BILL_AMT5": 2000,
    "BILL_AMT6": 1500,
    "PAY_AMT1": 4000,
    "PAY_AMT2": 3500,
    "PAY_AMT3": 3000,
    "PAY_AMT4": 2500,
    "PAY_AMT5": 2000,
    "PAY_AMT6": 1500,
}


def test_health_check():
    response = client.get("/health")
    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "ok"
    assert "versao_modelo" in body


def test_predicao_baixo_risco():
    response = client.post("/predict", json=CLIENTE_BASE)
    assert response.status_code == 200
    body = response.json()
    assert body["faixa_risco"] == "BAIXO"
    assert body["inadimplente_previsto"] is False
    assert 0.0 <= body["probabilidade_inadimplencia"] < 0.35
    assert len(body["principais_fatores"]) >= 1


def test_predicao_alto_risco():
    cliente_risco = {
        **CLIENTE_BASE,
        "LIMIT_BAL": 20000,
        "PAY_0": 2,
        "PAY_2": 2,
        "BILL_AMT1": 18500,
        "PAY_AMT1": 0,
    }
    response = client.post("/predict", json=cliente_risco)
    assert response.status_code == 200
    body = response.json()
    assert body["faixa_risco"] == "ALTO"
    assert body["inadimplente_previsto"] is True
    assert body["probabilidade_inadimplencia"] >= 0.65


def test_bloqueio_atributo_sensivel_lgpd():
    payload_com_sexo = {**CLIENTE_BASE, "SEX": 2}
    response = client.post("/predict", json=payload_com_sexo)
    assert response.status_code == 422


def test_bloqueio_idade_menor_que_18():
    payload_menor = {**CLIENTE_BASE, "AGE": 16}
    response = client.post("/predict", json=payload_menor)
    assert response.status_code == 422