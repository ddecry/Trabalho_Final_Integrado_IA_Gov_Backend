# Documento de governança de dados

Este índice reúne os itens da Seção 6 do enunciado e aponta onde cada um está.

| # | Item do enunciado | Nível | Onde está |
|---|---|---|---|
| 1 | Catálogo e dicionário de dados | Básico | [catalogo_dados.md](catalogo_dados.md), seções 1 a 3 |
| 2 | Classificação dos dados (LGPD e confidencialidade) | Básico | [classificacao_lgpd.md](classificacao_lgpd.md) |
| 3 | Proteção dos dados pessoais (quase-identificadores, k-anonimato, justificativa de cada atributo) | Básico | [protecao_dados.md](protecao_dados.md), seções 1 a 5 |
| 4 | Qualidade de dados (regras nas 4 dimensões, código e relatório antes/depois, regra também na API) | Básico | [catalogo_dados.md](catalogo_dados.md), seções 4 a 7 · `ml/inadimplencia-model/src/quality_rules.py` · `ml/inadimplencia-model/regras/quality_rules.json` · `ml/inadimplencia-model/reports/relatorio_qualidade.csv` |
| 5 | Papéis e responsabilidades (Data Owner, Steward, Custodian; controlador, operador, encarregado) | Básico | [papeis_e_segurança_da_informação.md](papeis_e_segurança_da_informação.md), seção 1 |
| 6 | Segurança e controle de acesso (matriz de papéis × recursos, criptografia, registro de acessos, DLP) | Básico | [papeis_e_segurança_da_informação.md](papeis_e_segurança_da_informação.md), seção 2 |
| 7 | Linhagem dos dados, com a versão de cada etapa | Extra | [linhagem_dados.md](linhagem_dados.md) |
| 8 | Direitos do titular (revisão de decisão automatizada, prazo, registro) e retenção | Extra | [protecao_dados.md](protecao_dados.md), seção 6 · tela de Revisões do front · rotas `/predicoes/{id}/revisao` e `/gestor/revisoes` |

## Resumo

- **Base:** Default of Credit Card Clients (UCI), baixada por script com conferência do hash; dados brutos fora do GitHub.
- **Proteção:** `ID` removido, `SEX` fora do modelo e recusado pela API, idade em faixas. Com supressão, a base compartilhável chega a k = 5.
- **Qualidade:** 30.000 → 29.965 linhas (35 duplicadas removidas, 399 códigos fora do dicionário corrigidos). As regras ficam num único `quality_rules.json`, usado pelo treino, pela API do modelo e pela API Java.
- **Acesso:** analista vê só o que é seu; gestor vê tudo e responde revisões. A permissão é conferida no back-end (JWT + perfil).
- **Revisão humana (LGPD, art. 20):** pedido pelo analista, parecer de um gestor diferente em até 15 dias, registrado com data, autor e resultado.
- **Retenção:** histórico de predições por 5 anos, depois anonimizado (CDC, art. 43).
