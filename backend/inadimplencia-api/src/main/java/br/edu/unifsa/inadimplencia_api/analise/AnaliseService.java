package br.edu.unifsa.inadimplencia_api.analise;

import br.edu.unifsa.inadimplencia_api.auditoria.Auditoria;
import br.edu.unifsa.inadimplencia_api.domain.Analise;
import br.edu.unifsa.inadimplencia_api.repository.AnaliseRepository;
import br.edu.unifsa.inadimplencia_api.security.Acesso;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import br.edu.unifsa.inadimplencia_api.web.Pagina;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.List;

import static br.edu.unifsa.inadimplencia_api.auditoria.Auditoria.Operacao.*;

@Service
public class AnaliseService {
    private final AnaliseRepository analises;
    private final Acesso acesso;
    private final ValidacaoDados validacao;
    private final ObjectMapper json;
    private final Clock relogio;
    private final Auditoria auditoria;

    public AnaliseService(AnaliseRepository analises, Acesso acesso, ValidacaoDados validacao,
                          ObjectMapper json, Clock relogio, Auditoria auditoria) {
        this.analises = analises;
        this.acesso = acesso;
        this.validacao = validacao;
        this.json = json;
        this.relogio = relogio;
        this.auditoria = auditoria;
    }

    @Transactional
    public AnaliseResponse criar(String email, AnaliseRequest pedido) {
        var usuario = acesso.usuario(email);
        JsonNode dados = json.valueToTree(pedido.dados());
        var alertas = validacao.validar(dados, pedido.dataReferencia());
        var analise = analises.save(new Analise(usuario, pedido.titulo().strip(), dados.toString(),
                pedido.dataReferencia(), relogio.instant()));
        auditoria.registrar(ANALISE_CRIADA, usuario.getId(), analise.getId());
        return resposta(analise, dados, alertas);
    }

    @Transactional(readOnly = true)
    public Pagina<AnaliseResponse> listar(String email, int pagina, int tamanho) {
        var usuario = acesso.usuario(email);
        var paginacao = Pagina.requisicao(pagina, tamanho);
        var resultado = acesso.gestor(usuario)
                ? analises.findByExcluidoEmIsNull(paginacao)
                : analises.findByUsuarioIdAndExcluidoEmIsNull(usuario.getId(), paginacao);
        return Pagina.de(resultado.map(this::respostaSalva));
    }

    @Transactional(readOnly = true)
    public AnaliseResponse consultar(String email, Long id) {
        var usuario = acesso.usuario(email);
        var analise = ativa(id);
        acesso.exigirLeitura(usuario, analise.getUsuario().getId());
        return respostaSalva(analise);
    }

    @Transactional
    public AnaliseResponse atualizar(String email, Long id, AnaliseRequest pedido) {
        var usuario = acesso.usuario(email);
        var analise = bloquear(id);
        acesso.exigirProprietario(usuario, analise.getUsuario().getId());
        JsonNode dados = json.valueToTree(pedido.dados());
        var alertas = validacao.validar(dados, pedido.dataReferencia());
        analise.atualizar(pedido.titulo().strip(), dados.toString(), pedido.dataReferencia(), relogio.instant());
        auditoria.registrar(ANALISE_ATUALIZADA, usuario.getId(), id);
        return resposta(analise, dados, alertas);
    }

    @Transactional
    public void excluir(String email, Long id) {
        var usuario = acesso.usuario(email);
        var analise = bloquear(id);
        acesso.exigirProprietario(usuario, analise.getUsuario().getId());
        analise.excluir(relogio.instant());
        auditoria.registrar(ANALISE_EXCLUIDA, usuario.getId(), id);
    }

    @Transactional(readOnly = true)
    public EntradaPredicao entradaParaPredicao(String email, Long id) {
        var usuario = acesso.usuario(email);
        var analise = ativa(id);
        acesso.exigirProprietario(usuario, analise.getUsuario().getId());
        var dados = json.readTree(analise.getDadosJson());
        var alertas = validacao.validar(dados, analise.getDataReferencia());
        return new EntradaPredicao(analise.getId(), usuario.getId(), analise.getDataReferencia(), dados, alertas);
    }

    private Analise ativa(Long id) {
        return analises.findByIdAndExcluidoEmIsNull(id)
                .orElseThrow(() -> new ErroApi(HttpStatus.NOT_FOUND, "Análise não encontrada."));
    }

    private Analise bloquear(Long id) {
        return analises.bloquearAtiva(id)
                .orElseThrow(() -> new ErroApi(HttpStatus.NOT_FOUND, "Análise não encontrada."));
    }

    private AnaliseResponse respostaSalva(Analise analise) {
        var dados = json.readTree(analise.getDadosJson());
        return resposta(analise, dados, validacao.alertas(dados, analise.getDataReferencia()));
    }

    private AnaliseResponse resposta(Analise analise, JsonNode dados, List<String> alertas) {
        return new AnaliseResponse(analise.getId(), analise.getUsuario().getId(), analise.getTitulo(),
                analise.getDataReferencia(), dados, alertas, analise.getCriadoEm(), analise.getAtualizadoEm());
    }

    public record EntradaPredicao(Long analiseId, Long usuarioId, String dataReferencia,
                                  JsonNode dados, List<String> alertas) {
    }
}
