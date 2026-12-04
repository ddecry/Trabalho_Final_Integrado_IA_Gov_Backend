# Model Card — Modelo de Previsão de Inadimplência

**Projeto:** Trabalho Final Integrado — IA, Governança e Backend  
**Variante:** A — Credit Card Default Risk  
**Versão do modelo:** 1.2.0  
**Algoritmo:** RandomForest  
**Data do treinamento:** 03/12/2026  
**Status:** Modelo treinado e disponibilizado para inferência por API.

---

## 1. Identificação do modelo

Este documento apresenta as características, a finalidade, os dados utilizados, o processo de treinamento, os resultados de avaliação e as limitações do modelo de previsão de inadimplência de cartão de crédito.

O modelo foi desenvolvido com Python e Scikit-learn, utilizando um pipeline de pré-processamento e classificação. A versão documentada é a 1.2.0, identificada nos metadados gerados durante o treinamento.

## 2. Finalidade e uso pretendido

O modelo tem como finalidade estimar a probabilidade de um cliente apresentar inadimplência no pagamento de cartão de crédito no período seguinte.

A partir de informações sobre limite de crédito, histórico de pagamentos, valores das faturas e pagamentos realizados, o sistema calcula uma probabilidade de inadimplência e classifica o resultado em três faixas de risco:

- **Baixo:** probabilidade inferior a 43% (abaixo do limiar de decisão, o modelo não aponta risco).
- **Médio:** probabilidade igual ou superior a 43% e inferior a 65%.
- **Alto:** probabilidade igual ou superior a 65%.

Além da faixa de risco, o sistema informa se a previsão ultrapassou o limiar de decisão de 0,43 e apresenta até três fatores comportamentais associados ao resultado (explicação local).

### 2.1 Usuário, erro mais custoso e métrica principal

- **Alvo:** `default payment next month` (1 = o cliente não paga a próxima fatura).
- **Usuário:** analista de crédito e equipe de cobrança.
- **Erro mais custoso: falso negativo.** Se o modelo diz que um cliente que vai atrasar está tranquilo, a emissora perde a chance de oferecer renegociação e o atraso vira prejuízo. Já o falso positivo custa só um contato a mais com um cliente que pagaria de qualquer jeito.
- **Métrica principal: recall** da classe inadimplente. O ROC-AUC é usado para comparar os modelos (não depende do limiar) e a precisão é acompanhada para o número de alarmes falsos não ficar alto demais.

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

### 3.2 Vazamento de dados e colunas removidas

Todas as colunas usadas são de meses **anteriores** à fatura prevista (abril a setembro de 2005), então estariam disponíveis no momento da decisão. Nenhuma delas é calculada a partir do alvo.

| Coluna | Removida? | Justificativa |
|---|---|---|
| `ID` | Sim | Identificador da linha. Não tem relação com o risco e identifica o cliente. |
| `SEX` | Sim | Dado pessoal que pode gerar discriminação (LGPD, art. 6º, IX). |
| `default payment next month` | Sim (é o alvo) | É o que o modelo prevê. Se entrasse como atributo, seria vazamento total. |
| `AGE` | Generalizada | Vira `FAIXA_ETARIA` para reduzir a identificação. |
| `PAY_*`, `BILL_AMT*`, `PAY_AMT*` | Não | Histórico dos 6 meses anteriores. Na variante A elas são permitidas. |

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

Foram avaliados um baseline e três algoritmos de classificação:

- **DummyClassifier** (baseline, sempre prevê a classe mais comum).
- Regressão Logística (LogisticRegression).
- Floresta Aleatória (RandomForest).
- HistGradientBoosting.

A seleção foi realizada por busca aleatória de hiperparâmetros, utilizando ROC-AUC como critério de avaliação em validação cruzada estratificada com cinco divisões.

O baseline teve ROC-AUC de 0,50 e recall 0, ou seja, não identifica nenhum inadimplente. Todos os modelos ganharam dele com folga. O RandomForest apresentou o melhor resultado entre os modelos avaliados na validação cruzada e foi selecionado para a versão 1.2.0.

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

A escolha do limiar de decisão foi realizada com previsões fora dos folds do conjunto de treinamento (o teste não participa). Como a métrica principal é o recall, foi escolhido o **maior limiar que ainda identifica pelo menos 70% dos inadimplentes**.

O limiar selecionado foi 0,43. Na versão 1.1.0 o limiar era 0,58, escolhido pelo F1, e o recall no teste era de apenas 54%.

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
| **Recall (métrica principal)** | **0,6863** |
| Precisão | 0,4007 |
| F1-score | 0,5060 |
| ROC-AUC | 0,7752 |
| PR-AUC | 0,5539 |
| Limiar aplicado | 0,43 |

ROC-AUC na validação cruzada (5 folds estratificados):

| Modelo | ROC-AUC CV |
|---|---:|
| DummyClassifier (baseline) | 0,5000 |
| LogisticRegression | 0,7674 |
| HistGradientBoosting | 0,7883 |
| **RandomForest (escolhido)** | **0,7886** |

### 7.2 Matriz de confusão (teste, 5.993 clientes)

| | Previsto: paga | Previsto: inadimplente |
|---|---:|---:|
| **Real: paga** | 3.306 | 1.361 (falso positivo) |
| **Real: inadimplente** | 416 (falso negativo) | 910 |

O modelo deixa passar 416 de 1.326 inadimplentes. Em troca, gera 1.361 alarmes falsos: de cada 10 clientes apontados, cerca de 4 realmente atrasam. Para o uso pretendido (oferecer renegociação), esse custo é aceitável.

### 7.3 Importância global dos atributos

Calculada por permutação no conjunto de teste: cada coluna é embaralhada e medimos quanto o ROC-AUC cai. Lista completa em `ml/inadimplencia-model/reports/importancia_global.csv`.

| Atributo | Queda no ROC-AUC |
|---|---:|
| `PAY_0` (situação do pagamento em setembro) | 0,0710 |
| `LIMIT_BAL` (limite de crédito) | 0,0213 |
| `PAY_2` (situação em agosto) | 0,0150 |
| `BILL_AMT1` (fatura de setembro) | 0,0114 |
| `PAY_4`, `PAY_3`, `PAY_6`, `PAY_5` | 0,007 a 0,010 |
| `EDUCATION`, `MARRIAGE`, faixa etária | ≈ 0 |

O atraso mais recente é de longe o que mais pesa. Os dados cadastrais quase não influenciam, o que é bom do ponto de vista de discriminação.

### 7.4 Explicação local

Cada predição traz até três fatores do próprio cliente (por exemplo, "Atraso crítico de 2 meses na fatura mais recente"), gerados pela função `explicar_fatores_cliente` a partir dos mesmos sinais que aparecem no topo da importância global. Eles são exibidos na tela de resultado.

Os resultados demonstram capacidade de distinguir clientes com diferentes níveis de risco, mas as métricas também indicam que o modelo apresenta erros de classificação. Portanto, suas previsões não devem ser interpretadas como certezas.

### 7.5 Análise de erros

Gerada por `model/analise_erros.py` no mesmo conjunto de teste (resultado completo em `reports/analise_erros.csv`).

| Grupo (situação em setembro) | Clientes | % inadimplentes | % de inadimplentes que o modelo deixou passar (FN) | % de bons pagadores apontados à toa (FP) |
|---|---:|---:|---:|---:|
| Em dia / sem consumo | 1.737 | 15,1 | 53,2 | 25,8 |
| Rotativo (pagou parte) | 2.917 | 13,6 | **66,4** | 15,5 |
| 1 mês de atraso | 718 | 33,4 | 5,4 | 82,6 |
| 2+ meses de atraso | 621 | 68,8 | 0,0 | **100,0** |

- **Onde mais erra para menos:** clientes que estavam em dia ou no rotativo em setembro e mesmo assim atrasaram. O sinal mais forte do modelo (`PAY_0`) não mostra nada nesses casos, então a maioria passa como risco baixo. Para o analista, isso significa que **um resultado "Baixo" não garante que o cliente vai pagar**, principalmente se ele vem pagando só uma parte da fatura.
- **Onde mais erra para mais:** quem já está atrasado. Todo cliente com 2+ meses de atraso é apontado, inclusive os 31% que acabam pagando. A consequência é um contato de cobrança/renegociação desnecessário, que é o erro mais barato.
- **Limite de crédito:** o falso negativo sobe com o limite (21,5% até 50 mil; 48,4% acima de 240 mil). Clientes de limite alto que atrasam são mais difíceis de detectar.
- **Idade e sexo:** as taxas de erro ficam próximas entre os grupos (FN de 26% a 34% nas faixas mais numerosas; 29,9% feminino × 33,4% masculino). O sexo não é usado pelo modelo; ele só é usado aqui para medir viés.

## 8. Limitações e riscos

O modelo apresenta algumas limitações que precisam ser consideradas durante sua utilização:

- **Dados históricos:** a base utilizada corresponde a informações de 2005, podendo não representar adequadamente o comportamento atual dos clientes.
- **Limitação geográfica:** os dados são provenientes de Taiwan, não representando necessariamente o perfil de clientes brasileiros.
- **Generalização:** o desempenho obtido no conjunto de teste não garante resultados equivalentes em outras populações.
- **Erros de classificação:** o modelo pode classificar incorretamente clientes que irão ou não apresentar inadimplência.
- **Dependência dos dados de entrada:** informações incorretas, incompletas ou fora do contexto original podem prejudicar as previsões.
- **Faixas de risco:** as classificações são divisões definidas no projeto e não representam garantias sobre o comportamento financeiro do cliente.

O modelo não deve ser utilizado isoladamente para aprovar, negar ou limitar crédito.

### 8.1 Usos indevidos

- Negar crédito ou cancelar o cartão automaticamente com base só na faixa de risco.
- Usar o resultado para aumentar juros ou cobrar o cliente antes de qualquer atraso.
- Aplicar o modelo a outros produtos (empréstimo, financiamento) ou a outra população sem retreinar e reavaliar.
- Tentar reidentificar clientes a partir das predições guardadas.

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