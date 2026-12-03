package br.edu.unifsa.inadimplencia_api.predicao;

import br.edu.unifsa.inadimplencia_api.analise.AnaliseService.EntradaPredicao;
import br.edu.unifsa.inadimplencia_api.auditoria.Auditoria;
import br.edu.unifsa.inadimplencia_api.domain.Predicao;
import br.edu.unifsa.inadimplencia_api.domain.RevisaoHumana;
import br.edu.unifsa.inadimplencia_api.modelo.ResultadoModelo;
import br.edu.unifsa.inadimplencia_api.repository.AnaliseRepository;
import br.edu.unifsa.inadimplencia_api.repository.PredicaoRepository;
import br.edu.unifsa.inadimplencia_api.repository.RevisaoHumanaRepository;
import br.edu.unifsa.inadimplencia_api.repository.UsuarioRepository;
import br.edu.unifsa.inadimplencia_api.revisao.RevisaoResponse;
import br.edu.unifsa.inadimplencia_api.security.Acesso;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import br.edu.unifsa.inadimplencia_api.web.Pagina;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.List;

import static br.edu.unifsa.inadimplencia_api.auditoria.Auditoria.Operacao.*;

@Service
public class HistoricoService {
    private static final TypeReference<List<String>> LISTA_TEXTO = new TypeReference<>() {};

    private final PredicaoRepository predicoes;
    private final AnaliseRepository analises;
    private final UsuarioRepository usuarios;
    private final RevisaoHumanaRepository revisoes;
    private final Acesso acesso;
    private final ObjectMapper json;
    private final Auditoria auditoria;

    public HistoricoService(PredicaoRepository predicoes, AnaliseRepository analises, UsuarioRepository usuarios,
                            RevisaoHumanaRepository revisoes, Acesso acesso, ObjectMapper json, Auditoria auditoria) {
        this.predicoes = predicoes;
        this.analises = analises;
        this.usuarios = usuarios;
        this.revisoes = revisoes;
        this.acesso = acesso;
        this.json = json;
        this.auditoria = auditoria;
    }

    @Transactional
    public PredicaoResponse gravar(EntradaPredicao entrada, ResultadoModelo resultado) {
        var analise = analises.getReferenceById(entrada.analiseId());
        var usuario = usuarios.getReferenceById(entrada.usuarioId());
        var predicao = predicoes.save(new Predicao(analise, usuario, entrada.dados().toString(), entrada.dataReferencia(),
                resultado.inadimplentePrevisto(), resultado.probabilidade(), resultado.faixaRisco(),
                json.writeValueAsString(resultado.fatores()), resultado.versaoModelo(), resultado.aviso(),
                json.writeValueAsString(entrada.alertas())));
        auditoria.registrar(PREDICAO_REGISTRADA, entrada.usuarioId(), predicao.getId());
        return resposta(predicao, null);
    }

    @Transactional(readOnly = true)
    public Pagina<PredicaoResponse> listar(String email, Long analiseId, FiltroPredicoes filtro, int pagina, int tamanho) {
        var usuario = acesso.usuario(email);
        if (analiseId != null) {
            var analise = analises.findById(analiseId)
                    .orElseThrow(() -> new ErroApi(HttpStatus.NOT_FOUND, "Análise não encontrada."));
            acesso.exigirLeitura(usuario, analise.getUsuario().getId());
        }
        Long usuarioPermitido = filtro.usuarioId();
        if (!acesso.gestor(usuario)) {
            if (usuarioPermitido != null && !usuario.getId().equals(usuarioPermitido)) {
                throw new ErroApi(HttpStatus.FORBIDDEN, "O analista só pode consultar o próprio histórico.");
            }
            usuarioPermitido = usuario.getId();
        }
        var resultado = predicoes.findAll(filtro.consulta(analiseId, usuarioPermitido), Pagina.requisicao(pagina, tamanho));
        var porPredicao = new HashMap<Long, RevisaoHumana>();
        if (resultado.hasContent()) {
            var ids = resultado.getContent().stream().map(Predicao::getId).toList();
            revisoes.findByPredicaoIdInOrderByCriadoEmDescIdDesc(ids)
                    .forEach(revisao -> porPredicao.putIfAbsent(revisao.getPredicao().getId(), revisao));
        }
        auditoria.registrar(HISTORICO_CONSULTADO, usuario.getId(), analiseId);
        return Pagina.de(resultado.map(predicao -> resposta(predicao, porPredicao.get(predicao.getId()))));
    }

    @Transactional(readOnly = true)
    public PredicaoResponse consultar(String email, Long id) {
        var usuario = acesso.usuario(email);
        var predicao = predicoes.findById(id)
                .orElseThrow(() -> new ErroApi(HttpStatus.NOT_FOUND, "Predição não encontrada."));
        acesso.exigirLeitura(usuario, predicao.getUsuario().getId());
        var revisao = revisoes.findFirstByPredicaoIdOrderByCriadoEmDescIdDesc(id).orElse(null);
        auditoria.registrar(HISTORICO_CONSULTADO, usuario.getId(), id);
        return resposta(predicao, revisao);
    }

    private PredicaoResponse resposta(Predicao predicao, RevisaoHumana revisao) {
        var analise = predicao.getAnalise();
        return new PredicaoResponse(predicao.getId(), analise == null ? null : analise.getId(),
                predicao.getUsuario().getId(), predicao.getCriadoEm(), predicao.getDataReferencia(),
                json.readTree(predicao.getEntradaJson()), predicao.isInadimplentePrevisto(), predicao.getProbabilidade(),
                predicao.getFaixaRisco(), textos(predicao.getFatoresJson()), predicao.getVersaoModelo(),
                predicao.getAviso(), textos(predicao.getAlertasJson()), revisao == null ? null : RevisaoResponse.de(revisao));
    }

    private List<String> textos(String valor) {
        return valor == null ? List.of() : json.readValue(valor, LISTA_TEXTO);
    }
}
