# Linhagem dos dados

## 1. Objetivo

Este documento registra a origem dos dados e o caminho percorrido até a geração de uma predição de risco de inadimplência. A linhagem permite identificar os arquivos, scripts e versões envolvidos em cada etapa.

## 2. Diagrama do fluxo

```mermaid
flowchart TD
    A[ dado bruto\nUCI Default of Credit Card Clients\nXLS original — SHA-256 validado ]
    B[Download e leitura\n`src/download.py`\nArquivo: `data/dataset_inadimplencia.xls`]
    C[Preparação dos dados para treino\n`model/train.py`\nRemove ID e duplicatas; separa TARGET]
    D[Transformação e criação de atributos\n`model/transformers.py`\nRemove ID e SEX; cria FAIXA_ETARIA e 8 atributos derivados]
    E[Divisão e treinamento\n`model/train.py`\nTreino/teste estratificado; validação cruzada]
    F[Modelo treinado\n`model/artifacts/pipeline_v1.joblib`\nVersão registrada: 1.2.0]
    G[Predição\n`model/predict.py` ou `model/api.py`\nProbabilidade, faixa de risco e fatores]

    A --> B --> C --> D --> E --> F --> G
```

## 3. Descrição e identificação das etapas

| **Etapa** | **Origem / Artefato** | **Processamento / Tratamento realizado** | **Identificação / Versão** |
|:---|:---|:---|:---|
| **1. Dado bruto** | UCI – *Default of Credit Card Clients* (Taiwan, 2005) | Base original disponibilizada em formato XLS. Integridade verificada por meio de hash SHA-256. | Hash: `30c6be3abd8dcfd3e6096c828bad8c2f011238620f5369220bd60cfc82700933` |
| **2. Download e leitura** | `src/download.py`<br>`data/dataset_inadimplencia.xls` | Realiza o download da base quando necessário, verifica sua integridade, efetua a leitura da planilha e renomeia `default payment next month` para `DEFAULT`. | Script sem versão própria declarada. Hash utilizado para identificação do arquivo bruto. |
| **3. Preparação para treino** | `model/train.py` | Remove a coluna `ID`, elimina registros duplicados e separa as variáveis preditoras (`X`) da variável-alvo (`TARGET`). | Implementação presente no código de treinamento. Sem versão específica do dataset tratado. |
| **4. Transformação dos dados** | `model/transformers.py`<br>`LimpezaEFeaturesCredito` | Remove `ID` e `SEX`, converte `AGE` em `FAIXA_ETARIA`, normaliza `EDUCATION` e `MARRIAGE` e cria oito atributos comportamentais. | Transformações integradas à pipeline do modelo **1.1.0**. |
| **5. Treinamento e avaliação** | `model/train.py` | Realiza a divisão estratificada dos dados em treino (80%) e teste (20%), validação cruzada com cinco partes e comparação com um baseline (DummyClassifier) e busca de hiperparâmetros entre três classificadores. | Código de treinamento associado à versão **1.2.0**. |
| **6. Modelo treinado** | `model/artifacts/pipeline_v1.joblib` | Armazena a pipeline treinada, contemplando as etapas de transformação, pré-processamento e classificação. | Versão: **1.1.0**.<br>Algoritmo selecionado: **Random Forest**. |
| **7. Predição** | `model/predict.py`<br>`model/api.py` | Recebe os atributos de entrada, executa a pipeline e retorna a probabilidade, a classificação, a faixa de risco, os fatores explicativos e a versão do modelo utilizado. | Versão informada na resposta da API: **1.1.0** (`versao_modelo`). |

## 4. Versão e rastreabilidade do modelo

A versão registrada nos metadados do artefato é **1.2.0**. O arquivo `model/artifacts/metadata.json` também registra o algoritmo selecionado, hiperparâmetros, limiar de decisão, data do treinamento, quantidade de registros de treino e teste e métricas de avaliação.

Na versão disponível no projeto:

- Algoritmo selecionado: `RandomForest`.
- Hiperparâmetros registrados: `n_estimators=300`, `min_samples_leaf=20`, `max_features=sqrt` e `max_depth=10`.
- Registros de treino: 23.972.
- Registros de teste: 5.993.
- Limiar de decisão registrado: 0,43 (maior limiar com recall de pelo menos 70%).
- Schema de entrada: versão `1.2.0`, em `model/artifacts/schema.json`.

A API disponibiliza a versão do modelo nos endpoints de consulta de saúde e de predição, permitindo relacionar o resultado à versão utilizada.
