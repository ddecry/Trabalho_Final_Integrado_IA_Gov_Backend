package br.edu.unifsa.inadimplencia_api.revisao;

import br.edu.unifsa.inadimplencia_api.auditoria.Auditoria;
import br.edu.unifsa.inadimplencia_api.domain.ResultadoRevisao;
import br.edu.unifsa.inadimplencia_api.domain.RevisaoHumana;
import br.edu.unifsa.inadimplencia_api.domain.StatusRevisao;
import br.edu.unifsa.inadimplencia_api.repository.PredicaoRepository;
import br.edu.unifsa.inadimplencia_api.repository.RevisaoHumanaRepository;
import br.edu.unifsa.inadimplencia_api.security.Acesso;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import br.edu.unifsa.inadimplencia_api.web.Pagina;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

import static br.edu.unifsa.inadimplencia_api.auditoria.Auditoria.Operacao.*;

@Service
public class RevisaoService {
    private final PredicaoRepository predicoes;
    private final RevisaoHumanaRepository revisoes;
    private final Acesso acesso;
    private final Clock relogio;
    private final Auditoria auditoria;

    public RevisaoService(PredicaoRepository predicoes, RevisaoHumanaRepository revisoes, Acesso acesso,
                          Clock relogio, Auditoria auditoria) {
        this.predicoes = predicoes;
        this.revisoes = revisoes;
        this.acesso = acesso;
        this.relogio = relogio;
        this.auditoria = auditoria;
    }

    @Transactional
    public RevisaoResponse solicitar(String email, Long predicaoId, String motivo) {
        var usuario = acesso.usuario(email);
        var predicao = predicoes.bloquear(predicaoId)
                .orElseThrow(() -> new ErroApi(HttpStatus.NOT_FOUND, "Predição não encontrada."));
        acesso.exigirProprietario(usuario, predicao.getUsuario().getId());
        if (revisoes.existsByPredicaoId(predicaoId)) {
            throw new ErroApi(HttpStatus.CONFLICT, "Já existe uma revisão para esta predição.");
        }
        var revisao = new RevisaoHumana();
        revisao.setPredicao(predicao);
        revisao.setSolicitadoPor(usuario);
        revisao.setMotivo(motivo.strip());
        var salva = revisoes.save(revisao);
        auditoria.registrar(REVISAO_SOLICITADA, usuario.getId(), salva.getId());
        return RevisaoResponse.de(salva);
    }

    @Transactional(readOnly = true)
    public RevisaoResponse consultar(String email, Long predicaoId) {
        var usuario = acesso.usuario(email);
        var predicao = predicoes.findById(predicaoId)
                .orElseThrow(() -> new ErroApi(HttpStatus.NOT_FOUND, "Predição não encontrada."));
        acesso.exigirLeitura(usuario, predicao.getUsuario().getId());
        var revisao = revisoes.findFirstByPredicaoIdOrderByCriadoEmDescIdDesc(predicaoId)
                .orElseThrow(() -> new ErroApi(HttpStatus.NOT_FOUND, "Revisão não encontrada."));
        auditoria.registrar(REVISOES_CONSULTADAS, usuario.getId(), revisao.getId());
        return RevisaoResponse.de(revisao);
    }

    @Transactional(readOnly = true)
    public Pagina<RevisaoResponse> listar(String email, StatusRevisao status, int pagina, int tamanho) {
        var gestor = acesso.usuario(email);
        acesso.exigirGestor(gestor);
        var paginacao = Pagina.requisicao(pagina, tamanho);
        var resultado = status == null ? revisoes.findAll(paginacao) : revisoes.findByStatus(status, paginacao);
        auditoria.registrar(REVISOES_CONSULTADAS, gestor.getId(), null);
        return Pagina.de(resultado.map(RevisaoResponse::de));
    }

    @Transactional
    public RevisaoResponse resolver(String email, Long id, ResultadoRevisao resultado, String justificativa) {
        var gestor = acesso.usuario(email);
        acesso.exigirGestor(gestor);
        var revisao = revisoes.bloquear(id)
                .orElseThrow(() -> new ErroApi(HttpStatus.NOT_FOUND, "Revisão não encontrada."));
        if (gestor.getId().equals(revisao.getPredicao().getUsuario().getId())
                || gestor.getId().equals(revisao.getSolicitadoPor().getId())) {
            throw new ErroApi(HttpStatus.FORBIDDEN, "A revisão exige um gestor diferente do responsável pela predição e pelo pedido.");
        }
        if (revisao.getStatus() != StatusRevisao.PENDENTE) {
            throw new ErroApi(HttpStatus.CONFLICT, "A revisão já foi concluída.");
        }
        revisao.resolver(gestor, resultado, justificativa.strip(), relogio.instant());
        auditoria.registrar(REVISAO_RESOLVIDA, gestor.getId(), id);
        return RevisaoResponse.de(revisao);
    }
}
