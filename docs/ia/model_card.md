# Model Card — Modelo de Previsão de Inadimplência

**Projeto:** Trabalho Final Integrado — IA, Governança e Backend  
**Variante:** A — Credit Card Default Risk  
**Versão do modelo:** 1.1.0  
**Algoritmo:** RandomForest  
**Data do treinamento:** 30/11/2026  
**Status:** Modelo treinado e disponibilizado para inferência por API.

---

## 1. Identificação do modelo

Este documento apresenta as características, a finalidade, os dados utilizados, o processo de treinamento, os resultados de avaliação e as limitações do modelo de previsão de inadimplência de cartão de crédito.

O modelo foi desenvolvido com Python e Scikit-learn, utilizando um pipeline de pré-processamento e classificação. A versão documentada é a 1.1.0, identificada nos metadados gerados durante o treinamento.

## 2. Finalidade e uso pretendido

O modelo tem como finalidade estimar a probabilidade de um cliente apresentar inadimplência no pagamento de cartão de crédito no período seguinte.

A partir de informações sobre limite de crédito, histórico de pagamentos, valores das faturas e pagamentos realizados, o sistema calcula uma probabilidade de inadimplência e classifica o resultado em três faixas de risco:

- **Baixo:** probabilidade inferior a 35%.
- **Médio:** probabilidade igual ou superior a 35% e inferior a 65%.
- **Alto:** probabilidade igual ou superior a 65%.

Além da faixa de risco, o sistema informa se a previsão ultrapassou o limiar de decisão de 0,58 e apresenta até três fatores comportamentais associados ao resultado.

O modelo deve ser utilizado como ferramenta de apoio à análise de crédito, não como substituto da avaliação de um profissional. A própria resposta da API apresenta esse aviso.

## 3. Dados utilizados

O modelo utiliza o conjunto de dados **Default of Credit Card Clients**, disponibilizado no UCI Machine Learning Repository.

A base contém 30.000 registros de clientes de cartão de crédito de Taiwan, referentes ao ano de 2005. O conjunto apresenta informações demográficas, limite de crédito, histórico de pagamentos, valores das faturas e pagamentos realizados.

A variável-alvo original, `default payment next month`, foi renomeada para `TARGET`, indicando se houve inadimplência no mês seguinte.

### 3.1 Variáveis utilizadas

As principais informações utilizadas pelo modelo são:

- `LIMIT_BAL`: limite de crédito concedido.
- `EDUCATION`: nível de escolaridade.
- `MARRIAGE`: situação matrimonial.
- `AGE`: idade, posteriormente transformada em faixa etária.
- `PAY_0` e `PAY_2` a `PAY_6`: histórico de situação dos pagamentos.
- `BILL_AMT1` a `BILL_AMT6`: valores das faturas dos últimos seis meses.
- `PAY_AMT1` a `PAY_AMT6`: valores pagos nos últimos seis meses.

### 3.2 Variáveis removidas ou generalizadas

Durante o pré-processamento:

- `ID` é removida por ser um identificador do cliente.
- `SEX` é removida do conjunto de atributos utilizados pelo modelo.
- `AGE` é transformada em faixas etárias: 18–25, 26–35, 36–45, 46–55 e 56 anos ou mais.
- Valores de `EDUCATION` iguais a 0, 5 ou 6 são agrupados na categoria 4.
- Valores de `MARRIAGE` iguais a 0 são agrupados na categoria 3.

Essas medidas reduzem a exposição de atributos identificadores e generalizam algumas informações. Entretanto, não garantem anonimização completa dos dados.

## 4. Pré-processamento e engenharia de atributos

O pré-processamento é realizado pela classe `LimpezaEFeaturesCredito`, integrada ao pipeline do Scikit-learn.

Além da padronização das categorias e da generalização da idade, são criadas oito variáveis comportamentais:

| Atributo derivado | Descrição |
|---|---|
| `QTD_MESES_ATRASO` | Quantidade de meses com atraso. |
| `MAX_ATRASO` | Maior atraso registrado no período. |
| `MEDIA_ATRASO` | Média dos atrasos registrados. |
| `TENDENCIA_ATRASO` | Diferença entre o atraso mais recente e o anterior disponível. |
| `USO_LIMITE_RECENTE` | Proporção da fatura mais recente em relação ao limite. |
| `USO_LIMITE_MEDIO` | Média do comprometimento do limite no período. |
| `VARIACAO_FATURA_6M` | Diferença entre a fatura mais recente e a mais antiga. |
| `TAXA_PAGAMENTO_6M` | Proporção paga em relação ao total faturado nos seis meses. |

Após essa etapa, as variáveis categóricas passam por One-Hot Encoding e as numéricas por RobustScaler.

## 5. Arquitetura e configuração do modelo

Foram avaliados três algoritmos de classificação:

- Regressão Logística (LogisticRegression).
- Floresta Aleatória (RandomForest).
- HistGradientBoosting.

A seleção foi realizada por busca aleatória de hiperparâmetros, utilizando ROC-AUC como critério de avaliação em validação cruzada estratificada com cinco divisões.

O RandomForest apresentou o melhor resultado entre os modelos avaliados na validação cruzada e foi selecionado para a versão 1.1.0.

### 5.1 Hiperparâmetros do modelo selecionado

| Parâmetro | Valor |
|---|---:|
| Número de árvores (`n_estimators`) | 300 |
| Profundidade máxima (`max_depth`) | 10 |
| Mínimo de amostras por folha (`min_samples_leaf`) | 20 |
| Número de atributos considerados (`max_features`) | sqrt |
| Balanceamento de classes | balanced |

O modelo utiliza `class_weight="balanced"` para considerar o desequilíbrio entre as classes durante o treinamento.

## 6. Processo de treinamento

A base foi dividida em conjuntos de treinamento e teste, utilizando:

- 80% dos registros para treinamento.
- 20% dos registros para teste.
- Divisão estratificada, preservando a proporção das classes.
- `random_state=42`, para permitir a reprodução da divisão.

O treinamento utilizou validação cruzada estratificada com cinco divisões para a seleção dos hiperparâmetros.

A escolha do limiar de decisão foi realizada com previsões fora dos folds do conjunto de treinamento, buscando o melhor F1-score em uma faixa de limiares entre 0,30 e 0,70.

O limiar selecionado foi 0,58.

### 6.1 Quantidade de registros

| Conjunto | Registros |
|---|---:|
| Treinamento | 23.972 |
| Teste | 5.993 |
| Total utilizado | 29.965 |

## 7. Avaliação e desempenho

O desempenho final foi medido no conjunto de teste, que não foi utilizado na seleção dos hiperparâmetros.

### 7.1 Métricas de avaliação

| Métrica | Resultado |
|---|---:|
| ROC-AUC | 0,7752 |
| PR-AUC | 0,5536 |
| F1-score | 0,5348 |
| Recall | 0,5392 |
| Precisão | 0,5304 |
| Limiar aplicado | 0,58 |

Na validação cruzada, o RandomForest obteve ROC-AUC de 0,7886, enquanto a Regressão Logística obteve 0,7674 e o HistGradientBoosting obteve 0,7883.

Os resultados demonstram capacidade de distinguir clientes com diferentes níveis de risco, mas as métricas também indicam que o modelo apresenta erros de classificação. Portanto, suas previsões não devem ser interpretadas como certezas.

## 8. Limitações e riscos

O modelo apresenta algumas limitações que precisam ser consideradas durante sua utilização:

- **Dados históricos:** a base utilizada corresponde a informações de 2005, podendo não representar adequadamente o comportamento atual dos clientes.
- **Limitação geográfica:** os dados são provenientes de Taiwan, não representando necessariamente o perfil de clientes brasileiros.
- **Generalização:** o desempenho obtido no conjunto de teste não garante resultados equivalentes em outras populações.
- **Erros de classificação:** o modelo pode classificar incorretamente clientes que irão ou não apresentar inadimplência.
- **Dependência dos dados de entrada:** informações incorretas, incompletas ou fora do contexto original podem prejudicar as previsões.
- **Faixas de risco:** as classificações são divisões definidas no projeto e não representam garantias sobre o comportamento financeiro do cliente.

O modelo não deve ser utilizado isoladamente para aprovar, negar ou limitar crédito.

## 9. Considerações éticas e privacidade

O projeto adota medidas de redução da exposição de dados pessoais durante o processamento:

- Remoção do identificador `ID`.
- Remoção do atributo `SEX` do conjunto de atributos utilizados pelo modelo.
- Generalização da idade em faixas etárias.
- Validação dos campos de entrada, rejeitando atributos extras como `ID` e `SEX`.

A API também apresenta fatores comportamentais associados à previsão, além de um aviso de que o resultado é uma estimativa estatística de apoio à decisão.

## 10. Referências

- UCI Machine Learning Repository. **Default of Credit Card Clients**. Disponível em: https://archive.ics.uci.edu/dataset/350/default+of+credit+card+clients.
- Yeh, I. C.; Lien, C. H. (2009). *The comparisons of data mining techniques for the predictive accuracy of probability of default of credit card clients*. Expert Systems with Applications, 36(2), 2473–2480.
- Scikit-learn. Documentação oficial: https://scikit-learn.org/.
- Lei nº 13.709/2018 — Lei Geral de Proteção de Dados Pessoais (LGPD).