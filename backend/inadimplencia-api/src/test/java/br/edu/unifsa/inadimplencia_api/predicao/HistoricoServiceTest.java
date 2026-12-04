package br.edu.unifsa.inadimplencia_api.predicao;

import br.edu.unifsa.inadimplencia_api.analise.AnaliseService.EntradaPredicao;
import br.edu.unifsa.inadimplencia_api.auditoria.Auditoria;
import br.edu.unifsa.inadimplencia_api.domain.*;
import br.edu.unifsa.inadimplencia_api.modelo.ResultadoModelo;
import br.edu.unifsa.inadimplencia_api.repository.*;
import br.edu.unifsa.inadimplencia_api.security.Acesso;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import br.edu.unifsa.inadimplencia_api.web.Pagina;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static br.edu.unifsa.inadimplencia_api.DadosTeste.*;
import static br.edu.unifsa.inadimplencia_api.auditoria.Auditoria.Operacao.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HistoricoServiceTest {
    private final AnaliseRepository analises = mock(AnaliseRepository.class);
    private final PredicaoRepository predicoes = mock(PredicaoRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final RevisaoHumanaRepository revisoes = mock(RevisaoHumanaRepository.class);
    private final Auditoria auditoria = mock(Auditoria.class);
    private final Usuario analista = usuario(4, Perfil.ANALISTA);
    private final Usuario gestor = usuario(8, Perfil.GESTOR);
    private final Usuario outro = usuario(9, Perfil.ANALISTA);
    private final Analise analise = new Analise(analista, "Caso", dados().toString(), null, AGORA);
    private final HistoricoService historico = new HistoricoService(predicoes, analises, usuarios, revisoes,
            new Acesso(usuarios), JSON, auditoria);
    private final FiltroPredicoes semFiltro = new FiltroPredicoes(null, null, null, null);

    @BeforeEach
    void preparar() {
        ReflectionTestUtils.setField(analise, "id", 11L);
        when(usuarios.findByEmail(analista.getEmail())).thenReturn(Optional.of(analista));
        when(usuarios.findByEmail(gestor.getEmail())).thenReturn(Optional.of(gestor));
        when(usuarios.findByEmail(outro.getEmail())).thenReturn(Optional.of(outro));
    }

    @Test
    void persisteEntradaOriginalMetadadosEAlertasDeCadaExecucao() {
        var resultado = new ResultadoModelo(true, 0.731, FaixaRisco.ALTO, List.of("Atraso"), "1.1.0", "Apoio");
        var entrada = new EntradaPredicao(11L, 4L, "2026-11", dados(), List.of("Alerta"));
        when(analises.getReferenceById(11L)).thenReturn(analise);
        when(usuarios.getReferenceById(4L)).thenReturn(analista);
        when(predicoes.save(any(Predicao.class))).thenAnswer(chamada -> {
            Predicao predicao = chamada.getArgument(0);
            ReflectionTestUtils.setField(predicao, "id", 60L);
            ReflectionTestUtils.setField(predicao, "criadoEm", AGORA);
            assertThat(predicao.getAnalise()).isSameAs(analise);
            assertThat(predicao.getUsuario()).isSameAs(analista);
            return predicao;
        });

        assertThat(historico.gravar(entrada, resultado)).isEqualTo(new PredicaoResponse(60L, 11L, 4L, AGORA,
                "2026-11", dados(), true, 0.731, FaixaRisco.ALTO, List.of("Atraso"), "1.1.0",
                "Apoio", List.of("Alerta"), null));
        verify(auditoria).registrar(PREDICAO_REGISTRADA, 4L, 60L);
    }

    @Test
    void paginaHistoricoEIncluiRevisaoDaPredicao() {
        var predicao = legado(20L);
        var revisao = new RevisaoHumana();
        ReflectionTestUtils.setField(revisao, "criadoEm", AGORA);
        revisao.setPredicao(predicao);
        revisao.setSolicitadoPor(analista);
        revisao.setMotivo("Conferir");
        when(analises.findById(11L)).thenReturn(Optional.of(analise));
        when(predicoes.findAll(anySpec(), eq(Pagina.requisicao(0, 20)))).thenReturn(new PageImpl<>(List.of(predicao)));
        when(revisoes.findByPredicaoIdInOrderByCriadoEmDescIdDesc(List.of(20L))).thenReturn(List.of(revisao));
        var pagina = historico.listar(gestor.getEmail(), 11L, new FiltroPredicoes(AGORA.minusSeconds(1), AGORA, 4L, FaixaRisco.BAIXO), 0, 20);
        assertThat(pagina.totalRegistros()).isEqualTo(1);
        assertThat(pagina.conteudo().getFirst().revisao().motivo()).isEqualTo("Conferir");
        verify(auditoria).registrar(HISTORICO_CONSULTADO, 8L, 11L);
    }

    @Test
    void restringeHistoricoDoAnalistaEAceitaPaginaVazia() {
        var somenteOutro = new FiltroPredicoes(null, null, 9L, null);
        assertThat(catchThrowableOfType(() -> historico.listar(analista.getEmail(), null, somenteOutro, 0, 20), ErroApi.class)
                .status()).isEqualTo(HttpStatus.FORBIDDEN);
        when(predicoes.findAll(anySpec(), eq(Pagina.requisicao(0, 20)))).thenReturn(Page.empty());
        assertThat(historico.listar(analista.getEmail(), null, semFiltro, 0, 20).conteudo()).isEmpty();
        verifyNoInteractions(revisoes);
    }

    @Test
    void negaHistoricoDeAnaliseAlheiaOuInexistente() {
        when(analises.findById(11L)).thenReturn(Optional.of(analise));
        assertThatThrownBy(() -> historico.listar(outro.getEmail(), 11L, semFiltro, 0, 20)).isInstanceOf(ErroApi.class);
        assertThatThrownBy(() -> historico.listar(analista.getEmail(), 12L, semFiltro, 0, 20)).isInstanceOf(ErroApi.class);
        verifyNoInteractions(predicoes, revisoes);
    }

    @Test
    void consultaPredicaoAnteriorAoCrudEPreservaPrivacidade() {
        when(predicoes.findById(20L)).thenReturn(Optional.of(legado(20L)));
        var consulta = historico.consultar(gestor.getEmail(), 20L);
        assertThat(consulta.analiseId()).isNull();
        assertThat(consulta.principaisFatores()).isEmpty();
        assertThat(consulta.alertas()).isEmpty();
        assertThat(consulta.entrada()).isEqualTo(dados());
        assertThatThrownBy(() -> historico.consultar(outro.getEmail(), 20L)).isInstanceOf(ErroApi.class);
        assertThatThrownBy(() -> historico.consultar(analista.getEmail(), 30L)).isInstanceOf(ErroApi.class);
    }

    @Test
    void validaIntervaloEUsuarioEmFiltro() {
        assertThatThrownBy(() -> new FiltroPredicoes(AGORA, AGORA, null, null)).isInstanceOf(ErroApi.class);
        assertThatThrownBy(() -> new FiltroPredicoes(null, null, 0L, null)).isInstanceOf(ErroApi.class);
        assertThatCode(() -> new FiltroPredicoes(AGORA, null, 4L, null)).doesNotThrowAnyException();
    }

    private Predicao legado(Long id) {
        var registro = new Predicao();
        ReflectionTestUtils.setField(registro, "id", id);
        registro.setUsuario(analista);
        registro.setEntradaJson(dados().toString());
        registro.setFaixaRisco(FaixaRisco.BAIXO);
        return registro;
    }

    private Specification<Predicao> anySpec() {
        return any();
    }
}
