# Trabalho Final Integrado — IA · Governança de Dados · Back-end

**UNIFSA — Engenharia de Software**
Sistema de apoio à decisão com IA, governança de dados e deploy web.

> 🚧 Projeto em construção. Este README descreve o que o sistema vai ser; as seções marcadas com _(a fazer)_ serão preenchidas pelo grupo ao longo do trabalho.

---

## Contexto escolhido

**Contexto 3 — Risco de inadimplência no cartão de crédito**
**Variante A — O cliente deixará de pagar a próxima fatura, considerando seu histórico de pagamentos?**

| | |
|---|---|
| **Problema** | A emissora de cartão quer identificar com antecedência os clientes com maior risco de não pagar a próxima fatura, para oferecer renegociação antes da inadimplência ou ajustar o limite. |
| **Usuário do sistema** | Analista de crédito e equipe de cobrança da emissora. |
| **Unidade de análise** | Cliente. |
| **Alvo** | `default payment next month` (1 = inadimplente, 0 = adimplente). |
| **Base** | [Default of Credit Card Clients — UCI](https://archive.ics.uci.edu/dataset/350/default+of+credit+card+clients): 30 mil clientes de um banco de Taiwan, abr–set/2005, 23 atributos, valores em NT$. |

## Como o sistema vai funcionar

```
Dados brutos (UCI)
   │  governança: catálogo, classificação LGPD, anonimização, regras de qualidade
   ▼
Dados tratados
   │  Pipeline scikit-learn (ColumnTransformer + classificador)
   ▼
Modelo serializado (.joblib) + metadados + esquema de entrada
   │
   ▼
API REST  ──  autenticação JWT, perfis, CRUD, histórico de predições, validação
   │
   ▼
Front-end web  ──  operador faz a análise · gestor/auditor acompanha
```

### Fluxo de uso
1. O **operador** (analista de crédito) faz login e preenche os dados de um cliente.
2. A API valida os dados pelas regras de qualidade e envia ao modelo.
3. O sistema devolve a **faixa de risco** (baixo, médio, alto), os **principais fatores** que influenciaram o resultado e o aviso de que é apenas **apoio à decisão**.
4. O operador pode **solicitar revisão humana** da predição.
5. O **gestor/auditor** consulta o histórico de todas as predições, filtra por período, usuário e faixa, e acompanha os pedidos de revisão.

### Telas
| Tela | Conteúdo |
|---|---|
| Login | Perfis operador e gestor/auditor |
| Predição | Formulário com os dados do cliente e validação |
| Resultado | Faixa de risco, principais fatores, aviso de apoio à decisão, botão "Solicitar revisão humana" |
| Auditoria (gestor) | Histórico com filtros e pedidos de revisão |
| Transparência | Model card resumido para o usuário |
| Privacidade | Quais dados são coletados, para quê, por quanto tempo e quem acessa |

## Estrutura prevista do repositório

```
data/        scripts para baixar e tratar os dados (dados brutos NÃO são versionados)
notebooks/   análise exploratória, governança/qualidade, modelagem
model/       artefatos do modelo e model card
docs/        documento de governança
backend/     API REST
frontend/    aplicação web
```

## Seções a preencher

- **Resultados do modelo** _(a fazer)_
- **Limitações** _(a fazer)_
- **Conformidade com a LGPD** _(a fazer)_
- **Instruções de execução** _(a fazer)_
- **Integrantes** _(a fazer)_

## Referências
- Yeh, I. C.; Lien, C. H. (2009). The comparisons of data mining techniques for the predictive accuracy of probability of default of credit card clients. *Expert Systems with Applications*, 36(2), 2473–2480.
- UCI Machine Learning Repository — Default of Credit Card Clients (id 350).
