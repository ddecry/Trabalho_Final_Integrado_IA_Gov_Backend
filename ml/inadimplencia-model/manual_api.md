# Manual de Integração — API de Risco de Inadimplência (Variante A)

Este documento descreve como iniciar o microsserviço de Machine Learning (FastAPI) e como o back-end em Java deve consumir os endpoints de predição e metadados.

---

## 1. Visão Geral da Arquitetura

O módulo de IA expõe o modelo treinado (`pipeline_v1.joblib`) via HTTP REST na porta `8000`. Toda a limpeza de categorias, engenharia de variáveis comportamentais e anonimização (LGPD) ocorre internamente na `Pipeline` do `scikit-learn`.

**Fluxo de comunicação:**
`Front-end` ➔ `Back-end (Java)` ➔ `POST http://localhost:8000/predict` ➔ `Back-end (grava log de auditoria)` ➔ `Front-end`

---

## 2. Como Subir a API Localmente

Na raiz do repositório (`Trabalho_Final_Integrado_IA_Gov_Backend`), ative o ambiente virtual Python e inicie o servidor Uvicorn:

```bash
source .venv/bin/activate
uvicorn api:app --app-dir ml/inadimplencia-model/model --reload --port 8000
```

* **URL Base:** `http://127.0.0.1:8000`
* **Documentação Interativa (Swagger):** `http://127.0.0.1:8000/docs`

---

## 3. Endpoints Disponíveis

| Método | Rota | Finalidade no Back-end |
| :--- | :--- | :--- |
| `GET` | `/health` | Verifica se o serviço de IA está ativo e retorna a versão carregada em memória. |
| `GET` | `/metadata` | Retorna as métricas de validação (`metadata.json`) e regras de domínio (`schema.json`) para alimentar a tela de **Transparência**. |
| `POST` | `/predict` | Recebe os dados de 1 cliente, calcula o risco de inadimplência e devolve os fatores explicativos. |

---

## 4. Contrato de Dados (`POST /predict`)

### Regras de Validação e Conformidade LGPD
* **Atributos proibidos:** `ID` e `SEX` **não devem ser enviados**. A API utiliza validação estrita (`extra="forbid"`) e rejeita automaticamente qualquer campo extra com **HTTP 422**.
* **Generalização:** O campo `AGE` é enviado como inteiro (`18` a `100`) e convertido internamente em faixa etária antes da inferência.

### Exemplo de Requisição (JSON)
```json
{
  "LIMIT_BAL": 20000,
  "EDUCATION": 2,
  "MARRIAGE": 1,
  "AGE": 29,
  "PAY_0": 2,
  "PAY_2": 2,
  "PAY_3": 0,
  "PAY_4": 0,
  "PAY_5": 0,
  "PAY_6": 0,
  "BILL_AMT1": 18500,
  "BILL_AMT2": 17900,
  "BILL_AMT3": 16000,
  "BILL_AMT4": 15000,
  "BILL_AMT5": 14000,
  "BILL_AMT6": 13000,
  "PAY_AMT1": 0,
  "PAY_AMT2": 1000,
  "PAY_AMT3": 1000,
  "PAY_AMT4": 1000,
  "PAY_AMT5": 1000,
  "PAY_AMT6": 1000
}
```

### Dicionário Rápido dos Campos de Entrada
* `LIMIT_BAL` (`float > 0`): Limite de crédito concedido.
* `EDUCATION` (`int`): `1` = Pós-graduação, `2` = Universidade, `3` = Ensino Médio, `4` = Outros.
* `MARRIAGE` (`int`): `1` = Casado, `2` = Solteiro, `3` = Outros.
* `AGE` (`int`, `18..100`): Idade do cliente em anos.
* `PAY_0, PAY_2..PAY_6` (`int`, `-2..9`): Status de pagamento nos últimos 6 meses (`-2` = sem consumo, `-1` = pago em dia, `0` = rotativo, `1..9` = meses de atraso). *Nota: a base não possui `PAY_1`.*
* `BILL_AMT1..6` (`float`): Valor da fatura nos últimos 6 meses (aceita valores negativos caso haja saldo credor).
* `PAY_AMT1..6` (`float >= 0`): Valor pago pelo cliente nos últimos 6 meses.

### Exemplo de Resposta (`200 OK`)
```json
{
  "inadimplente_previsto": true,
  "probabilidade_inadimplencia": 0.841,
  "faixa_risco": "ALTO",
  "principais_fatores": [
    "Atraso crítico de 2 meses na fatura mais recente",
    "Histórico recorrente de atraso em 2 dos últimos 6 meses",
    "Alto comprometimento do limite de crédito (92% utilizado na fatura atual)"
  ],
  "versao_modelo": "1.2.0",
  "aviso": "Este resultado é uma estimativa estatística de apoio à decisão e não substitui a avaliação do analista de crédito."
}
```

### Códigos de Status HTTP
* **`200 OK`**: Predição calculada com sucesso.
* **`422 Unprocessable Entity`**: Erro de validação (campo obrigatório ausente, valor fora do intervalo ou envio de campo proibido como `SEX`/`ID`).

---

## 5. Como Utilizar no Back-end (Java / Spring Boot)

### Responsabilidades do Back-end na Integração
1. Receber os dados do formulário enviados pelo Front-end.
2. Enviar o payload via `POST` para `http://localhost:8000/predict`.
3. Persistir o log de auditoria da consulta contendo: timestamp, usuário/analista, faixa de risco retornada, probabilidade e **`versao_modelo`** (sem armazenar `SEX` ou identificadores pessoais sensíveis).
4. Repassar o objeto de resposta (incluindo `principais_fatores` e `aviso`) ao Front-end.

### Exemplo de Cliente HTTP em Java (`RestClient`)

```java
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class InadimplenciaMlService {

    private final RestClient restClient;

    public InadimplenciaMlService() {
        this.restClient = RestClient.builder()
                .baseUrl("http://localhost:8000")
                .build();
    }

    public PredicaoResponseDTO consultarRisco(ClienteRequestDTO payload) {
        return restClient.post()
                .uri("/predict")
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(PredicaoResponseDTO.class);
    }
}
```

### Mapeamento dos DTOs em Java (`records`)

```java
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record ClienteRequestDTO(
    @JsonProperty("LIMIT_BAL") double limitBal,
    @JsonProperty("EDUCATION") int education,
    @JsonProperty("MARRIAGE") int marriage,
    @JsonProperty("AGE") int age,
    @JsonProperty("PAY_0") int pay0,
    @JsonProperty("PAY_2") int pay2,
    @JsonProperty("PAY_3") int pay3,
    @JsonProperty("PAY_4") int pay4,
    @JsonProperty("PAY_5") int pay5,
    @JsonProperty("PAY_6") int pay6,
    @JsonProperty("BILL_AMT1") double billAmt1,
    @JsonProperty("BILL_AMT2") double billAmt2,
    @JsonProperty("BILL_AMT3") double billAmt3,
    @JsonProperty("BILL_AMT4") double billAmt4,
    @JsonProperty("BILL_AMT5") double billAmt5,
    @JsonProperty("BILL_AMT6") double billAmt6,
    @JsonProperty("PAY_AMT1") double payAmt1,
    @JsonProperty("PAY_AMT2") double payAmt2,
    @JsonProperty("PAY_AMT3") double payAmt3,
    @JsonProperty("PAY_AMT4") double payAmt4,
    @JsonProperty("PAY_AMT5") double payAmt5,
    @JsonProperty("PAY_AMT6") double payAmt6
) {}

public record PredicaoResponseDTO(
    @JsonProperty("inadimplente_previsto") boolean inadimplentePrevisto,
    @JsonProperty("probabilidade_inadimplencia") double probabilidadeInadimplencia,
    @JsonProperty("faixa_risco") String faixaRisco,
    @JsonProperty("principais_fatores") List<String> principaisFatores,
    @JsonProperty("versao_modelo") String versaoModelo,
    @JsonProperty("aviso") String aviso
) {}
```