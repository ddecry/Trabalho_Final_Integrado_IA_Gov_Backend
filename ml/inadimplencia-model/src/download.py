import hashlib
import io
import urllib.request
import zipfile
from pathlib import Path

URL = "https://archive.ics.uci.edu/static/public/350/default+of+credit+card+clients.zip"
HASH_ORIGINAL = "30c6be3abd8dcfd3e6096c828bad8c2f011238620f5369220bd60cfc82700933"
ARQUIVO = Path(__file__).resolve().parents[1] / "data" / "dataset_inadimplencia.xls"


def baixar():
    if not ARQUIVO.exists():
        print("Baixando da UCI...")
        with urllib.request.urlopen(URL) as resposta:
            conteudo_zip = resposta.read()
        with zipfile.ZipFile(io.BytesIO(conteudo_zip)) as z:
            ARQUIVO.parent.mkdir(parents=True, exist_ok=True)
            ARQUIVO.write_bytes(z.read("default of credit card clients.xls"))

    # Integridade: o hash prova que o arquivo é idêntico ao original da UCI
    hash_arquivo = hashlib.sha256(ARQUIVO.read_bytes()).hexdigest()
    if hash_arquivo != HASH_ORIGINAL:
        raise ValueError("O arquivo não é o original da UCI!")
    print("Arquivo íntegro:", ARQUIVO.name)
    return ARQUIVO


def carregar():
    import pandas as pd

    # header=1: a 1ª linha da planilha tem rótulos genéricos (X1, X2...)
    df = pd.read_excel(baixar(), header=1, engine="calamine")
    # Mantém PAY_0 (nome da base e da API): PAY_0 = setembro, PAY_2 = agosto...
    return df.rename(columns={"default payment next month": "DEFAULT"})


if __name__ == "__main__":
    print(carregar().shape)