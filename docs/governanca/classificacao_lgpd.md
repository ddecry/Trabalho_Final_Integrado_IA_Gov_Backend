# Classificação dos dados — LGPD e confidencialidade

**Objetivo:** classificar cada atributo segundo a LGPD (Lei nº 13.709/2018) e definir
o nível de confidencialidade, ou seja, quem pode acessar cada dado.

**Premissa:** o dado original é de Taiwan, mas classificamos como se a base pertencesse
a uma emissora de cartão brasileira usando o sistema.

---

## 1. Base legal

O tratamento se apoia no **art. 7º, X — proteção do crédito**: prever inadimplência é
uma atividade de análise de risco de crédito.

## 2. Critérios da LGPD

| Categoria | Definição | Artigo |
|---|---|---|
| Dado pessoal | Informação ligada a pessoa natural identificada ou identificável | Art. 5º, I |
| Dado pessoal sensível | Origem racial ou étnica, religião, opinião política, filiação sindical, saúde, vida sexual, dado genético ou biométrico | Art. 5º, II |
| Dado não pessoal | Dado agregado ou anonimizado, que não permite identificar ninguém | Art. 12 |

**Conclusão:**
- Todos os atributos do cliente são **pessoais**, porque a emissora sabe a quem pertence cada registro.
- **Nenhum atributo é sensível.** `SEX` não é "vida sexual", mas pode gerar discriminação
  (art. 6º, IX), por isso fica fora do modelo.

## 3. Níveis de confidencialidade

| Nível | Significado | Quem acessa |
|---|---|---|
| Público | Pode ser divulgado | Qualquer pessoa |
| Interno | Uso da equipe, sem dados de clientes | Equipe do projeto |
| Confidencial | Dados de clientes; sigilo bancário (LC 105/2001) | Analista de crédito, equipe de cobrança e gestor, só para a finalidade |
| Restrito | Exposição causa dano direto ao cliente | Mínimo necessário, com registro de acesso |

## 4. Classificação de cada atributo

| Atributo | LGPD | Confidencialidade | Justificativa |
|---|---|---|---|
| ID | Pessoal | **Restrito** | Identifica diretamente o cliente; removido da base |
| SEX | Pessoal (não sensível) | Confidencial | Risco de discriminação; fora do modelo e recusado pela API |
| AGE / FAIXA_ETARIA | Pessoal | Confidencial | Ajuda a identificar; generalizado em faixas |
| EDUCATION | Pessoal | Confidencial | Ajuda a identificar o cliente |
| MARRIAGE | Pessoal | Confidencial | Ajuda a identificar o cliente |
| LIMIT_BAL | Pessoal | Confidencial | Financeiro (sigilo bancário) e ajuda a identificar |
| PAY_0, PAY_2 a PAY_6 | Pessoal | Confidencial | Histórico financeiro (sigilo bancário) |
| BILL_AMT1 a BILL_AMT6 | Pessoal | Confidencial | Histórico financeiro (sigilo bancário) |
| PAY_AMT1 a PAY_AMT6 | Pessoal | Confidencial | Histórico financeiro (sigilo bancário) |
| DEFAULT | Pessoal | **Restrito** | Revela inadimplência; exposição causa dano direto |
| Variáveis derivadas (8) | Pessoal | Confidencial | Calculadas a partir do histórico financeiro (sigilo bancário); ver catálogo, seção 3 |

## 5. Dados gerados pelo sistema

| Dado | LGPD | Confidencialidade | Justificativa |
|---|---|---|---|
| `data/processed/inadimplencia_limpa.csv` | Pessoal | **Restrito** | Contém DEFAULT (restrito); o arquivo herda o nível mais alto dos seus dados. Sem o ID, mas ainda permite identificar por combinação (ver proteção, seção 3) |
| Predição da API | Pessoal (inferido) | **Restrito** | Decisão automatizada: o cliente tem direito a revisão (art. 20), atendido pelo botão "Solicitar revisão humana" |
| `reports/*.csv` | Não pessoal | Interno | Só contagens; nenhum cliente individual |
| `regras/quality_rules.json` | Não pessoal | Interno | Só regras, sem dados |