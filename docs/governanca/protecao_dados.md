# Proteção dos dados pessoais

**Objetivo:** mostrar como os dados dos clientes são protegidos, medir o risco de alguém
ser identificado e justificar cada atributo mantido.

---

## 1. Medidas aplicadas

| Medida | Onde | Princípio da LGPD |
|---|---|---|
| Remoção do `ID` | Notebook — Limpeza | Necessidade (art. 6º, III) |
| Idade em faixas | Notebook e `model/transformers.py` | Necessidade (art. 6º, III) |
| SEX fora do modelo | `model/transformers.py` e API | Não discriminação (art. 6º, IX) |
| API recusa campos não previstos (ex.: ID e SEX) | `src/quality_rules.py` e `model/api.py` | Necessidade (art. 6º, III) |
| Dados brutos e tratados fora do GitHub | `.gitignore` | Segurança (art. 6º, VII) |
| Download com conferência do hash | `src/download.py` | Segurança (art. 6º, VII) |
| Relatórios só com totais | `reports/` | Segurança (art. 6º, VII) |
| Dados usados só para análise de risco de crédito (Variante A); nenhum reuso para outros fins | Todo o projeto | Finalidade (art. 6º, I) |
| Risco medido de forma estatística na própria base, sem cruzar com outras bases nem tentar reidentificar ninguém | Notebook — Risco de identificar os clientes | Segurança (art. 6º, VII); Seção 11 do enunciado |


## 2. Quase-identificadores

São atributos que, sozinhos, não identificam ninguém, mas **combinados** e cruzados com
outra base podem apontar uma pessoa.

| Atributo | Por que é quase-identificador |
|---|---|
| AGE | Idade é fácil de descobrir |
| SEX | Divide a base em dois grupos |
| EDUCATION | Informação comum em cadastros e redes sociais |
| MARRIAGE | Informação comum em cadastros |
| LIMIT_BAL | Valor bem específico; pode diferenciar clientes |

## 3. Risco de identificar os clientes (k-anonimato)

- **k-anonimato:** cada combinação de quase-identificadores aparece em pelo menos *k* clientes.
- **l-diversidade:** cada combinação tem pelo menos *l* valores diferentes de DEFAULT.
  Com l = 1, quem conhece os dados de alguém descobre se ele é inadimplente.
- **Meta: k ≥ 5**, valor usual em anonimização de dados: cada cliente se confunde com pelo
  menos outros 4, com pouca perda de registros.

As faixas de idade são as mesmas do modelo (18-25, 26-35, 36-45, 46-55, 56+).

Resultado (fonte: `reports/k_anonimato.csv`):

| Cenário | Grupos | k mínimo | Clientes únicos | % registros com k < 5 |
|---|---|---|---|---|
| 1. Base original | 10.517 | 1 | 5.130 | 50,12 |
| 2. Idade em faixas | 2.797 | 1 | 852 | 9,33 |
| 3. Idade e limite em faixas | 535 | 1 | 79 | 1,23 |
| 4. Sem SEX | 293 | 1 | 26 | 0,56 |
| **5. Sem SEX + supressão** | **216** | **5** | **0** | **0,00** |

**Conclusões:**
1. Na base original, **5.130 clientes são únicos**: o risco é alto.
2. As faixas reduzem o risco, mas **não bastam**: ainda sobram 26 únicos.
3. Com a supressão de **169 registros (0,56%)**, cada cliente se confunde com pelo menos
   outros 4 (**k = 5**).
4. **Limitação:** o l mínimo continua 1; ainda há grupos em que todos têm o mesmo DEFAULT.

## 4. Uso de cada versão da base

| Versão | Onde | Uso | Proteção |
|---|---|---|---|
| Bruta | `data/dataset_inadimplencia.xls` | Origem | Fora do GitHub |
| Limpa | `data/processed/inadimplencia_limpa.csv` | Relatórios de qualidade e k-anonimato; o `model/train.py` aplica a mesma limpeza direto na base bruta | Restrito, fora do GitHub; LIMIT_BAL exato, porque é a base do cálculo do uso do limite |
| Anonimizada | Cenário 5 | Compartilhamento fora da equipe | k = 5; o modelo usa a versão limpa (LIMIT_BAL exato) |

## 5. Justificativa de cada atributo mantido

| Atributo | Finalidade | Necessidade | Não discriminação |
|---|---|---|---|
| PAY_0, PAY_2 a PAY_6 | Núcleo da variante A (histórico de pagamento) | Alto: PAY_0 é o 3º mais importante (11,34%) | Comportamento, não característica pessoal |
| BILL_AMT1 a BILL_AMT6 | Nível de endividamento | Médio: 1,3% a 2,4% cada; dá contexto ao atraso | Comportamento |
| PAY_AMT1 a PAY_AMT6 | Capacidade de pagamento | Médio: 1,4% a 2,6% cada; complementa o PAY | Comportamento |
| LIMIT_BAL | Exposição ao crédito | Médio: 2,31% (15º de 30); também é a base do uso do limite | Monitorar: tem relação com a renda |
| Variáveis derivadas (8) | Resumem o histórico de pagamento (atraso, uso do limite, evolução da dívida) | Alto: MAX_ATRASO, QTD_MESES_ATRASO e MEDIA_ATRASO são 1º, 2º e 4º do modelo (10% a 12% cada); não coletam dado novo | Comportamento, não característica pessoal |
| FAIXA_ETARIA | Fase da vida financeira | Baixo: 0,58% (29º de 30). **Proposta: remover** | Monitorar viés por idade |
| EDUCATION | Estabilidade de renda | Baixo: 0,61% (28º de 30). **Proposta: remover** | Monitorar (indicador socioeconômico) |
| MARRIAGE | Responsabilidade financeira compartilhada | Baixo: 0,41% (30º de 30). **Proposta: remover** | Monitorar |
| SEX | **Fora do modelo** | Não é necessário para a finalidade | Art. 6º, IX; removido no pipeline e recusado pela API; mantido na base limpa só para medir viés |

**Fonte da necessidade:** importância global do modelo salvo (`model/artifacts/pipeline_v1.joblib`,
RandomForest v1.1.0), medida por impureza; nos categóricos, soma das colunas do OneHotEncoder. Na versão 1.2.0 a importância global oficial passou a ser por permutação (ver model card, seção 7.3); a ordem dos atributos principais se manteve.
Essa medida tende a subestimar categóricos, por isso a remoção deve ser confirmada pela equipe de IA
com a importância por permutação e com as métricas do modelo retreinado.

## 6. Retenção e descarte

| Dado | Por quanto tempo | Descarte |
|---|---|---|
| Base bruta e base limpa | Enquanto durar o projeto | Apagar dos computadores da equipe ao fim do projeto (art. 16) |
| Histórico de predições | 5 anos após a predição | Anonimizar ao fim do prazo (art. 16); 5 anos é o limite para informação negativa de crédito (CDC, art. 43, § 1º) |
| Relatórios e regras | Sem prazo | Não contêm dados pessoais |

## 7. Direitos do titular

| Direito (art. 18) | Como é atendido |
|---|---|
| Confirmação e acesso | O cliente pode pedir os dados usados na análise |
| Correção | Dados errados são corrigidos e passam de novo pelas regras de qualidade |
| Revisão de decisão automatizada (art. 20) | Botão "Solicitar revisão humana" na tela de resultado (detalhes abaixo) |
| Eliminação | Atendida quando não houver obrigação legal de guardar (ex.: proteção do crédito) |

### Como funciona a revisão humana (art. 20)

| Etapa | Como é feito |
|---|---|
| Quem pede | O cliente, pelo analista de crédito, que clica em "Solicitar revisão humana" |
| Quem analisa | Um **gestor/auditor**, diferente do analista que fez a predição |
| Prazo | Até **15 dias** (mesmo prazo do art. 19, II, para atender o titular) |
| O que é analisado | Os dados de entrada, a probabilidade, a faixa de risco e os principais fatores |
| Como é registrado | No histórico da predição: status (pendente, mantida ou alterada), revisor, data e justificativa |
| Resultado | A decisão final é sempre humana; o modelo é só apoio à decisão |