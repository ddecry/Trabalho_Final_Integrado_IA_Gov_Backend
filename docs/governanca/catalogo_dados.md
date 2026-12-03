# Catálogo de dados

**Objetivo:** descrever a base usada no projeto: de onde vem, o que significa cada coluna,
quais valores são válidos e como foi tratada.

---

## 1. Ficha da base

| Item | Descrição |
|---|---|
| Nome | Default of Credit Card Clients |
| Fonte | UCI Machine Learning Repository (id 350) — Yeh & Lien (2009) |
| Licença | CC BY 4.0 |
| Origem dos dados | Banco emissor de cartão de crédito de Taiwan |
| Período | abril a setembro de 2005 |
| Unidade monetária | Dólar de Taiwan (NT$) |
| Volume bruto | 30.000 linhas × 25 colunas (ID + 23 atributos + alvo) |
| Volume limpo | 29.965 linhas × 24 colunas |
| Arquivo bruto | `ml/inadimplencia-model/data/dataset_inadimplencia.xls` (fora do GitHub) |
| Integridade | SHA-256 `30c6be3abd8dcfd3e6096c828bad8c2f011238620f5369220bd60cfc82700933` |
| Responsável (data steward) | Davi — Dados e Qualidade |

## 2. Como a base é obtida e lida

| Etapa | Onde | Detalhe |
|---|---|---|
| Download | `src/download.py` | Baixa o arquivo da UCI e confere o hash SHA-256 |
| Leitura | `src/download.py` | `header=1`: a 1ª linha da planilha tem rótulos genéricos (X1, X2...); os nomes reais estão na 2ª |
| Nome do PAY | `src/download.py` | Mantém `PAY_0` (nome da base e da API). PAY_0 = setembro; não existe PAY_1 |
| Renomeação | `src/download.py` | `default payment next month` → `DEFAULT` |
| Limpeza | `notebooks/01_dados_qualidade.ipynb` | Ver seção 4 |
| Aplicação no modelo | `model/transformers.py` e `model/api.py` | A limpeza e as regras de erro são aplicadas a cada cliente novo da API |

## 3. Dicionário de dados

Índice dos meses: **PAY_0 = setembro**, PAY_2 = agosto, PAY_3 = julho, PAY_4 = junho, PAY_5 = maio, **PAY_6 = abril** (2005). Em BILL_AMT e PAY_AMT: 1 = setembro ... 6 = abril.

| Coluna | Descrição | Tipo | Valores válidos | % faltante | Origem | Responsável |
|---|---|---|---|---|---|---|
| ID | Identificador do cliente | Inteiro | 1 a 30.000 | 0,00 | UCI | Davi |
| LIMIT_BAL | Limite de crédito (individual + familiar) | Numérico | ≥ 1 (na base: 10.000 a 1.000.000) | 0,00 | UCI | Davi |
| SEX | Sexo | Categórico | 1 = masculino, 2 = feminino | 0,00 | UCI | Davi |
| EDUCATION | Escolaridade | Categórico | 1 = pós-graduação, 2 = universidade, 3 = ensino médio, 4 = outros | 0,00 (1,15 disfarçado) | UCI | Davi |
| MARRIAGE | Estado civil | Categórico | 1 = casado, 2 = solteiro, 3 = outros | 0,00 (0,18 disfarçado) | UCI | Davi |
| AGE | Idade em anos | Inteiro | 18 a 100 (na base: 21 a 79) | 0,00 | UCI | Davi |
| PAY_0, PAY_2 a PAY_6 | Situação de pagamento no mês | Ordinal | -1 = em dia; 1 a 9 = meses de atraso; -2 e 0 = não documentados | 0,00 | UCI | Davi |
| BILL_AMT1 a BILL_AMT6 | Valor da fatura no mês | Numérico | Qualquer valor (negativo = saldo credor) | 0,00 | UCI | Davi |
| PAY_AMT1 a PAY_AMT6 | Valor pago no mês | Numérico | ≥ 0 | 0,00 | UCI | Davi |
| DEFAULT | Inadimplente no mês seguinte (alvo; chamado `TARGET` no `train.py`) | Binário | 0 = não, 1 = sim | 0,00 | UCI | Davi |
| FAIXA_ETARIA | Faixa etária | Categórico | 18-25, 26-35, 36-45, 46-55, 56+ | 0,00 | Derivada de AGE | Davi |
| QTD_MESES_ATRASO | Meses com atraso no semestre | Inteiro | 0 a 6 | 0,00 | Derivada (`model/transformers.py`) | Vinicius |
| MAX_ATRASO | Pior atraso do semestre | Inteiro | 0 a 9 | 0,00 | Derivada (`model/transformers.py`) | Vinicius |
| MEDIA_ATRASO | Média de meses de atraso no semestre | Numérico | 0 a 9 | 0,00 | Derivada (`model/transformers.py`) | Vinicius |
| TENDENCIA_ATRASO | Atraso de setembro menos o de agosto (positivo = piora) | Inteiro | -9 a 9 | 0,00 | Derivada (`model/transformers.py`) | Vinicius |
| USO_LIMITE_RECENTE | Fatura de setembro ÷ limite | Numérico | Qualquer valor (negativo = saldo credor) | 0,00 | Derivada (`model/transformers.py`) | Vinicius |
| USO_LIMITE_MEDIO | Média das faturas ÷ limite | Numérico | Qualquer valor | 0,00 | Derivada (`model/transformers.py`) | Vinicius |
| VARIACAO_FATURA_6M | Fatura de setembro menos a de abril | Numérico | Qualquer valor (NT$) | 0,00 | Derivada (`model/transformers.py`) | Vinicius |
| TAXA_PAGAMENTO_6M | Total pago ÷ total faturado no semestre | Numérico | ≥ 0 (1 quando não houve fatura) | 0,00 | Derivada (`model/transformers.py`) | Vinicius |

**Sobre o % faltante:** a base não tem nenhum valor nulo. Mas há **faltantes disfarçados**:
códigos que existem na base sem significado no dicionário oficial
(EDUCATION 0, 5 e 6 = 345 registros; MARRIAGE 0 = 54 registros).

**Sobre as variáveis derivadas:** são criadas pelo pipeline do modelo a partir de PAY, BILL_AMT,
PAY_AMT e LIMIT_BAL. Não trazem dado pessoal novo; só resumem o histórico de pagamento.

## 4. Tratamento de cada coluna

| Coluna | Tratamento | Motivo |
|---|---|---|
| ID | **Removida** | Identifica o cliente diretamente e não ajuda a prever |
| EDUCATION | 0, 5 e 6 → 4 (outros) | Códigos fora do dicionário |
| MARRIAGE | 0 → 3 (outros) | Código fora do dicionário |
| AGE | Substituída por `FAIXA_ETARIA` | A faixa basta para a finalidade e dificulta identificar o cliente |
| SEX | Mantida só na base limpa; **fora do modelo e recusada pela API** | Risco de discriminação (art. 6º, IX); guardada só para medir viés |
| PAY_0, PAY_2 a PAY_6 | Códigos -2 e 0 mantidos | Ver seção 5 |
| Linhas duplicadas | 35 removidas | Ver seção 5 |
| Demais colunas | Sem alteração | Valores dentro do esperado |

## 5. Inconsistências encontradas

| Inconsistência | Volume | Decisão | Justificativa |
|---|---|---|---|
| EDUCATION 0, 5 e 6 | 345 registros | Recodificado para 4 | Fora do dicionário. Custo: "desconhecido" e "outros" viram uma só categoria |
| MARRIAGE 0 | 54 registros | Recodificado para 3 | Fora do dicionário |
| PAY com -2 e 0 | 120.334 ocorrências | **Mantidos** | São a maioria dos registros e carregam informação (hipótese mais citada: -2 = sem consumo; 0 = pagou o mínimo). Apagar destruiria sinal |
| PAY com código 1 quase só em PAY_0 | 3.688 em PAY_0; 28 ou menos nos demais | Mantido e documentado | Indica que a codificação dos meses antigos não segue o dicionário |
| BILL_AMT negativo | 3.932 faturas | Mantido; alerta nas regras de qualidade | Saldo credor é possível (pagamento a mais ou estorno) |
| "Pagou em dia" com pagamento zero | 325 a 519 por mês | Mantido; alerta nas regras de qualidade | Comparado com a fatura do **mês anterior**, porque o pagamento de setembro quita a fatura de agosto. No mesmo mês, o número sai inflado (860 a 1.095) |
| Linhas duplicadas | 35 | Removidas | Não há como distinguir os clientes. Removidas **antes** das faixas de idade, para não criar duplicados artificiais |
| Dados de 2005 | — | Limitação documentada | Época da crise do cartão em Taiwan: os padrões podem não valer hoje |

## 6. Regras de qualidade

Definidas em `src/quality_rules.py` e exportadas em `regras/quality_rules.json` para o back-end.

| Dimensão | Regra | Resultado |
|---|---|---|
| Completude | Campos obrigatórios preenchidos | Erro |
| Acurácia | Tipo numérico, valores válidos, mínimo e máximo | Erro |
| Acurácia | API recusa campos não previstos (ex.: ID e SEX) | Erro |
| Consistência | Fatura negativa | Alerta |
| Consistência | "Pagou em dia" sem pagar a fatura anterior | Alerta |
| Consistência | Atraso que cresce mais de 1 mês por mês | Alerta |
| Tempestividade | Data de referência no futuro | Erro |
| Tempestividade | Data de referência fora do formato AAAA-MM | Erro |
| Tempestividade | Dados com mais de 2 meses | Alerta |

- **Erro:** dado impossível; a API rejeita (HTTP 422).
- **Alerta:** dado possível, mas incomum; as regras aceitam e sinalizam (os alertas estão em `regras/quality_rules.json` para a API e o back-end).
- **Tempestividade:** a API do modelo não recebe a data de referência (recusa campos extras); a regra fica em `regras/quality_rules.json` para o back-end aplicar.

## 7. Resultado da limpeza

Fonte: `reports/relatorio_qualidade.csv`

| Indicador | Antes | Depois |
|---|---|---|
| Linhas | 30.000 | 29.965 |
| Valores nulos | 0 | 0 |
| Duplicados | 35 | 0 |
| EDUCATION inválida | 345 | 0 |
| MARRIAGE inválido | 54 | 0 |
| **Registros reprovados nas regras** | **399** | **0** |