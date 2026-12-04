package br.edu.unifsa.inadimplencia_api;

import br.edu.unifsa.inadimplencia_api.analise.AnaliseRequest;
import br.edu.unifsa.inadimplencia_api.domain.Perfil;
import br.edu.unifsa.inadimplencia_api.domain.Usuario;
import br.edu.unifsa.inadimplencia_api.modelo.ModeloHttpStub;
import br.edu.unifsa.inadimplencia_api.repository.AnaliseRepository;
import br.edu.unifsa.inadimplencia_api.repository.PredicaoRepository;
import br.edu.unifsa.inadimplencia_api.repository.UsuarioRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static br.edu.unifsa.inadimplencia_api.DadosTeste.JSON;
import static br.edu.unifsa.inadimplencia_api.modelo.ModeloHttpStub.PREDICAO;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:fluxo;DB_CLOSE_DELAY=-1")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FluxoApiTest {
    private static final String ANALISTA = "analista@test.local";
    private static final String GESTOR = "gestor@test.local";
    private static final String OUTRO = "segundo-analista@test.local";
    private static final String SENHA_OUTRO = "SenhaOutro@2026";
    private static final String PEDIDO_REVISAO = "{\"motivo\":\"Conferir os pagamentos.\"}";
    private static final String PARECER = "{\"resultado\":\"ALTERADA\",\"justificativa\":\"Análise humana concluída.\"}";
    private static final ModeloHttpStub MODELO = new ModeloHttpStub();

    @LocalServerPort
    private int porta;
    @Autowired
    private UsuarioRepository usuarios;
    @Autowired
    private AnaliseRepository analises;
    @Autowired
    private PredicaoRepository predicoes;
    @Autowired
    private PasswordEncoder encoder;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private String tokenAnalista;
    private String tokenGestor;
    private String tokenOutro;

    @DynamicPropertySource
    static void modelo(DynamicPropertyRegistry registro) {
        registro.add("app.modelo.url", MODELO::url);
    }

    @BeforeAll
    void autenticar() {
        usuarios.save(novoAnalista(OUTRO, SENHA_OUTRO));
        tokenAnalista = login(ANALISTA, "TestAnalista@2026");
        tokenGestor = login(GESTOR, "TestGestor@2026");
        tokenOutro = login(OUTRO, SENHA_OUTRO);
    }

    @BeforeEach
    void configurarModelo() {
        MODELO.predicao(200, PREDICAO, Duration.ZERO);
        MODELO.metadados(200, ModeloHttpStub.METADADOS);
    }

    @AfterAll
    static void encerrarModelo() {
        MODELO.close();
    }

    @Test
    void separaFalhaDeAutenticacaoDeFaltaDePermissao() {
        var anonimo = chamar("GET", "/analises", null, null);
        assertThat(anonimo.statusCode()).isEqualTo(401);
        assertThat(anonimo.headers().firstValue("WWW-Authenticate")).contains("Bearer");
        assertThat(JSON.readTree(anonimo.body()).path("mensagem").asString()).contains("Autenticação");
        responder("GET", "/analises", "token-invalido", null, 401);
        responder("POST", "/auth/login", null, "{\"email\":\"analista@test.local\",\"senha\":\"errada\"}", 401);
        responder("POST", "/auth/login", null, "{\"email\":\"invalido\",\"senha\":\"\"}", 422);
        assertThat(responder("GET", "/auth/me", tokenAnalista, null, 200).at("/permissoes/0").asString())
                .isEqualTo("ROLE_ANALISTA");
        assertThat(responder("GET", "/gestor/ping", tokenAnalista, null, 403).path("mensagem").asString())
                .isEqualTo("Acesso negado.");
        responder("GET", "/gestor/ping", tokenGestor, null, 200);
    }

    @Test
    void tokenDeContaDesativadaDeixaDeDarAcesso() {
        var conta = usuarios.save(novoAnalista("conta-desativada@test.local", "ContaDesativada@2026"));
        var token = login(conta.getEmail(), "ContaDesativada@2026");
        conta.setAtivo(false);
        usuarios.save(conta);
        responder("GET", "/auth/me", token, null, 401);
        responder("POST", "/auth/login", null, JSON.createObjectNode().put("email", conta.getEmail())
                .put("senha", "ContaDesativada@2026").toString(), 401);
    }

    @Test
    void fazCrudEPredicoesComHistoricoIndependenteDaAnaliseAtual() {
        var respostaCriacao = chamar("POST", "/analises", tokenAnalista, AnaliseRequest.EXEMPLO);
        assertThat(respostaCriacao.statusCode()).isEqualTo(201);
        var analise = JSON.readTree(respostaCriacao.body());
        var rota = "/analises/" + analise.path("id").asLong();
        assertThat(respostaCriacao.headers().firstValue("Location")).contains(rota);
        assertThat(responder("GET", rota, tokenAnalista, null, 200).path("titulo").asString()).contains("demonstração");
        responder("GET", rota, tokenOutro, null, 404);
        responder("GET", rota, tokenGestor, null, 200);
        var minhas = responder("GET", "/analises", tokenAnalista, null, 200);
        assertThat(minhas.path("totalRegistros").asLong()).isPositive();
        assertThat(responder("GET", "/analises", tokenOutro, null, 200).path("totalRegistros").asLong()).isZero();
        assertThat(responder("GET", "/analises", tokenGestor, null, 200).path("totalRegistros").asLong())
                .isGreaterThanOrEqualTo(minhas.path("totalRegistros").asLong());
        responder("POST", rota + "/predicoes", tokenOutro, null, 404);
        responder("PUT", rota, tokenGestor, AnaliseRequest.EXEMPLO, 404);
        responder("DELETE", rota, tokenOutro, null, 404);

        var primeiraResposta = chamar("POST", rota + "/predicoes", tokenAnalista, null);
        assertThat(primeiraResposta.statusCode()).isEqualTo(201);
        var primeira = JSON.readTree(primeiraResposta.body());
        assertThat(primeiraResposta.headers().firstValue("Location")).contains("/predicoes/" + primeira.path("id").asLong());
        assertThat(primeira.path("versaoModelo").asString()).isEqualTo("1.1.0");
        assertThat(primeira.path("aviso").asString()).contains("apoio");
        assertThat(primeira.path("faixaRisco").asString()).isEqualTo("ALTO");
        assertThat(primeira.at("/principaisFatores/0").asString()).isEqualTo("Atraso recente");

        var dadosAtuais = JSON.readTree(AnaliseRequest.EXEMPLO).deepCopy();
        var pedido = (tools.jackson.databind.node.ObjectNode) dadosAtuais;
        pedido.put("dataReferencia", "2020-01");
        pedido.withObjectProperty("dados").put("LIMIT_BAL", 35000).put("BILL_AMT1", -10);
        responder("PUT", rota, tokenAnalista, pedido.toString(), 200);
        var segunda = responder("POST", rota + "/predicoes", tokenAnalista, null, 201);
        assertThat(segunda.path("id").asLong()).isNotEqualTo(primeira.path("id").asLong());
        assertThat(segunda.path("dataReferencia").asString()).isEqualTo("2020-01");
        assertThat(segunda.path("alertas").size()).isGreaterThanOrEqualTo(2);
        assertThat(MODELO.ultimaPredicao().dados().has("DATA_REFERENCIA")).isFalse();
        assertThat(MODELO.ultimaPredicao().dados().path("BILL_AMT1").asInt()).isEqualTo(-10);

        var usuarioId = primeira.path("usuarioId").asLong();
        var inicio = Instant.parse(primeira.path("criadoEm").asString()).minusSeconds(1);
        var fim = Instant.parse(segunda.path("criadoEm").asString()).plusSeconds(1);
        var filtrado = responder("GET", "/predicoes?usuarioId=" + usuarioId + "&faixaRisco=ALTO&inicio=" + inicio
                + "&fim=" + fim + "&tamanho=1", tokenGestor, null, 200);
        assertThat(filtrado.path("conteudo").size()).isEqualTo(1);
        assertThat(filtrado.path("totalRegistros").asLong()).isGreaterThanOrEqualTo(2);
        assertThat(responder("GET", "/predicoes?faixaRisco=BAIXO&usuarioId=" + usuarioId, tokenGestor, null, 200)
                .path("totalRegistros").asLong()).isZero();
        responder("GET", "/predicoes?usuarioId=" + usuarioId, tokenOutro, null, 403);
        responder("GET", "/predicoes/" + primeira.path("id").asLong(), tokenOutro, null, 404);

        responder("DELETE", rota, tokenAnalista, null, 204);
        responder("GET", rota, tokenAnalista, null, 404);
        responder("POST", rota + "/predicoes", tokenAnalista, null, 404);
        responder("GET", rota + "/predicoes", tokenOutro, null, 404);
        var historico = responder("GET", rota + "/predicoes", tokenGestor, null, 200);
        assertThat(historico.path("totalRegistros").asLong()).isEqualTo(2);
        assertThat(historico.at("/conteudo/0/entrada/LIMIT_BAL").asInt()).isEqualTo(35000);
        assertThat(historico.at("/conteudo/1/entrada/LIMIT_BAL").asInt()).isEqualTo(50000);
    }

    @Test
    void validaJsonESanitizaErrosSemPersistirDadosInvalidos() {
        var totalAnterior = analises.count();
        var pedido = JSON.createObjectNode().put("titulo", "Caso").set("dados", DadosTeste.dados().put("ID", 10).put("SEX", 1));
        var invalidos = responder("POST", "/analises", tokenAnalista, pedido.toString(), 422);
        assertThat(invalidos.path("campos").propertyNames()).containsExactlyInAnyOrder("dados.ID", "dados.SEX");
        responder("POST", "/analises", tokenAnalista, "{\"titulo\":\"Caso\"}", 422);
        responder("POST", "/analises", tokenAnalista, "{\"titulo\":123,\"dados\":{}}", 400);
        responder("POST", "/analises", tokenAnalista, "{\"titulo\":\"Caso\",\"dados\":{},\"ID\":7}", 400);
        responder("POST", "/analises", tokenAnalista, "{\"titulo\":\"Caso\",\"dados\":{\"AGE\":18,\"AGE\":19}}", 400);
        responder("POST", "/analises", tokenAnalista, "{", 400);
        responder("GET", "/analises?pagina=-1", tokenAnalista, null, 400);
        responder("GET", "/predicoes?faixaRisco=ERRADO", tokenGestor, null, 400);
        responder("GET", "/predicoes?inicio=2026-12-02T00:00:00Z&fim=2026-12-01T00:00:00Z", tokenGestor, null, 400);
        responder("PATCH", "/analises", tokenAnalista, "{}", 405);
        responder("GET", "/rota-inexistente", tokenAnalista, null, 404);
        var tipoInvalido = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + porta + "/analises"))
                .header("Authorization", "Bearer " + tokenAnalista).header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString("texto")).build();
        assertThat(http.sendAsync(tipoInvalido, HttpResponse.BodyHandlers.ofString()).join().statusCode()).isEqualTo(415);
        assertThat(analises.count()).isEqualTo(totalAnterior);
    }

    @Test
    void mostraFalhaDoModeloSemCriarUmaPredicao() {
        var rota = criarAnalise(tokenAnalista);
        var anterior = predicoes.count();
        MODELO.predicao(500, "{\"message\":\"interno\"}", Duration.ZERO);
        assertThat(responder("POST", rota + "/predicoes", tokenAnalista, null, 502).path("mensagem").asString())
                .doesNotContain("interno");
        MODELO.predicao(422, "{\"detail\":\"interno\"}", Duration.ZERO);
        responder("POST", rota + "/predicoes", tokenAnalista, null, 422);
        assertThat(predicoes.count()).isEqualTo(anterior);
    }

    @Test
    void solicitaUmaUnicaRevisaoMesmoComPedidosConcorrentesERegistraParecer() {
        var rota = criarAnalise(tokenAnalista);
        var predicao = responder("POST", rota + "/predicoes", tokenAnalista, null, 201);
        var caminho = "/predicoes/" + predicao.path("id").asLong() + "/revisao";
        responder("GET", caminho, tokenAnalista, null, 404);
        responder("POST", caminho, tokenOutro, PEDIDO_REVISAO, 404);
        responder("POST", caminho, tokenAnalista, "{\"motivo\":\"\"}", 422);

        var um = CompletableFuture.supplyAsync(() -> chamar("POST", caminho, tokenAnalista, PEDIDO_REVISAO));
        var dois = CompletableFuture.supplyAsync(() -> chamar("POST", caminho, tokenAnalista, PEDIDO_REVISAO));
        assertThat(new int[]{um.join().statusCode(), dois.join().statusCode()}).containsExactlyInAnyOrder(201, 409);

        var revisao = responder("GET", caminho, tokenAnalista, null, 200);
        var enderecoGestor = "/gestor/revisoes/" + revisao.path("id").asLong();
        assertThat(revisao.path("status").asString()).isEqualTo("PENDENTE");
        responder("GET", "/gestor/revisoes", tokenAnalista, null, 403);
        assertThat(responder("GET", "/gestor/revisoes?status=PENDENTE", tokenGestor, null, 200)
                .path("totalRegistros").asLong()).isGreaterThanOrEqualTo(1);
        responder("PUT", enderecoGestor, tokenAnalista, PARECER, 403);
        responder("PUT", enderecoGestor, tokenGestor, "{\"resultado\":0,\"justificativa\":\"Parecer\"}", 400);
        var resolvida = responder("PUT", enderecoGestor, tokenGestor, PARECER, 200);
        assertThat(resolvida.path("resultado").asString()).isEqualTo("ALTERADA");
        assertThat(resolvida.path("status").asString()).isEqualTo("CONCLUIDA");
        assertThat(resolvida.path("revisorId").asLong()).isPositive();
        assertThat(resolvida.path("resolvidoEm").asString()).isNotBlank();
        responder("PUT", enderecoGestor, tokenGestor, PARECER, 409);

        var preservada = responder("GET", "/predicoes/" + predicao.path("id").asLong(), tokenAnalista, null, 200);
        assertThat(preservada.path("faixaRisco")).isEqualTo(predicao.path("faixaRisco"));
        assertThat(preservada.at("/revisao/resultado").asString()).isEqualTo("ALTERADA");
    }

    @Test
    void gestorNaoPodeResolverRevisaoDePredicaoPropria() {
        var rota = criarAnalise(tokenGestor);
        var predicao = responder("POST", rota + "/predicoes", tokenGestor, null, 201);
        var revisao = responder("POST", "/predicoes/" + predicao.path("id").asLong() + "/revisao",
                tokenGestor, PEDIDO_REVISAO, 201);
        responder("PUT", "/gestor/revisoes/" + revisao.path("id").asLong(), tokenGestor, PARECER, 403);
    }

    @Test
    void publicaSwaggerEOsMetadadosDoModelo() {
        var spec = responder("GET", "/v3/api-docs", null, null, 200);
        assertThat(spec.path("paths").propertyNames()).contains("/analises", "/analises/{id}/predicoes", "/predicoes",
                "/gestor/revisoes", "/predicoes/{id}/revisao", "/modelo/metadados");
        assertThat(spec.at("/components/securitySchemes/bearerAuth/scheme").asString()).isEqualTo("bearer");
        assertThat(spec.at("/paths/~1analises/post/security/0").has("bearerAuth")).isTrue();
        assertThat(spec.at("/paths/~1analises/post/requestBody/content/application~1json/example").isMissingNode()).isFalse();
        assertThat(chamar("GET", "/swagger-ui/index.html", null, null).statusCode()).isEqualTo(200);
        responder("GET", "/modelo/metadados", null, null, 401);
        assertThat(responder("GET", "/modelo/metadados", tokenAnalista, null, 200).at("/metadata/versao_modelo").asString())
                .isEqualTo("1.1.0");
    }

    private String criarAnalise(String token) {
        var resposta = chamar("POST", "/analises", token, AnaliseRequest.EXEMPLO);
        assertThat(resposta.statusCode()).isEqualTo(201);
        return resposta.headers().firstValue("Location").orElseThrow();
    }

    private Usuario novoAnalista(String email, String senha) {
        var usuario = new Usuario();
        usuario.setNome("Analista de teste");
        usuario.setEmail(email);
        usuario.setPerfil(Perfil.ANALISTA);
        usuario.setSenhaHash(encoder.encode(senha));
        return usuario;
    }

    private String login(String email, String senha) {
        var credenciais = JSON.createObjectNode().put("email", email).put("senha", senha);
        return responder("POST", "/auth/login", null, credenciais.toString(), 200).path("token").asString();
    }

    private JsonNode responder(String metodo, String caminho, String token, String corpo, int status) {
        var resposta = chamar(metodo, caminho, token, corpo);
        assertThat(resposta.statusCode()).as("%s %s: %s", metodo, caminho, resposta.body()).isEqualTo(status);
        return JSON.readTree(resposta.body());
    }

    private HttpResponse<String> chamar(String metodo, String caminho, String token, String corpo) {
        var construtor = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + porta + caminho))
                .timeout(Duration.ofSeconds(10));
        if (token != null) {
            construtor.header("Authorization", "Bearer " + token);
        }
        if (corpo != null) {
            construtor.header("Content-Type", "application/json");
        }
        var requisicao = construtor.method(metodo, corpo == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(corpo)).build();
        return http.sendAsync(requisicao, HttpResponse.BodyHandlers.ofString()).join();
    }
}
