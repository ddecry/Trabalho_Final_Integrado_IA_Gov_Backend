import numpy as np
import pandas as pd
from sklearn.base import BaseEstimator, TransformerMixin


class LimpezaEFeaturesCredito(BaseEstimator, TransformerMixin):

    def fit(self, X, y=None):
        return self

    def transform(self, X):
        df = X.copy()

        # descarta identificador e atributo sensível
        df = df.drop(columns=["ID", "SEX"], errors="ignore")

        # Normalização dos valores das colunas "education" e "marriage"(de acordo com o dicionario fornecido pelo site)
        if "EDUCATION" in df.columns:
            df["EDUCATION"] = df["EDUCATION"].replace({0: 4, 5: 4, 6: 4})
        if "MARRIAGE" in df.columns:
            df["MARRIAGE"] = df["MARRIAGE"].replace({0: 3})

        # Separação grupos de idades
        if "AGE" in df.columns:
            df["FAIXA_ETARIA"] = pd.cut(
                df["AGE"],
                bins=[17, 25, 35, 45, 55, 120],
                labels=["18-25", "26-35", "36-45", "46-55", "56+"],
            ).astype(str)
            df = df.drop(columns=["AGE"])

        # Engenharia de features comportamentais (Variante A)
        cols_pay = ["PAY_0", "PAY_2", "PAY_3", "PAY_4", "PAY_5", "PAY_6"]
        cols_bill = [f"BILL_AMT{i}" for i in range(1, 7)]
        cols_pay_amt = [f"PAY_AMT{i}" for i in range(1, 7)]

        # Quantidade de meses em atraso (valores > 0 indicam meses de atraso)
        df["QTD_MESES_ATRASO"] = (df[cols_pay] > 0).sum(axis=1)

        # Pior atraso registrado no semestre
        df["MAX_ATRASO"] = df[cols_pay].clip(lower=0).max(axis=1)

        # Média de meses de atraso no semestre
        df["MEDIA_ATRASO"] = df[cols_pay].clip(lower=0).mean(axis=1)

        # Trajetória de atraso: positivo indica piora recente em relação ao mês anterior
        df["TENDENCIA_ATRASO"] = df["PAY_0"].clip(lower=0) - df["PAY_2"].clip(lower=0)

        # Comprometimento atual e médio do limite
        limite_seguro = df["LIMIT_BAL"].replace(0, np.nan)
        df["USO_LIMITE_RECENTE"] = (df["BILL_AMT1"] / limite_seguro).fillna(0.0)
        df["USO_LIMITE_MEDIO"] = (df[cols_bill].mean(axis=1) / limite_seguro).fillna(0.0)

        # Evolução da dívida no semestre (fatura mais recente menos a mais antiga)
        df["VARIACAO_FATURA_6M"] = df["BILL_AMT1"] - df["BILL_AMT6"]

        # Proporção paga sobre o total faturado nos 6 meses
        total_faturado = df[cols_bill].clip(lower=0).sum(axis=1)
        total_pago = df[cols_pay_amt].sum(axis=1)
        df["TAXA_PAGAMENTO_6M"] = np.where(
            total_faturado > 0, total_pago / total_faturado, 1.0
        )

        return df