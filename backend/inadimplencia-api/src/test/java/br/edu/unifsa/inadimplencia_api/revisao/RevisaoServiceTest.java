package br.edu.unifsa.inadimplencia_api.revisao;

import br.edu.unifsa.inadimplencia_api.auditoria.Auditoria;
import br.edu.unifsa.inadimplencia_api.domain.*;
import br.edu.unifsa.inadimplencia_api.repository.*;
import br.edu.unifsa.inadimplencia_api.security.Acesso;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import br.edu.unifsa.inadimplencia_api.web.Pagina;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static br.edu.unifsa.inadimplencia_api.DadosTeste.*;
import static br.edu.unifsa.inadimplencia_api.auditoria.Auditoria.Operacao.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class RevisaoServiceTest {
    private final PredicaoRepository predicoes = mock(PredicaoRepository.class);
    private final RevisaoHumanaRepository revisoes = mock(RevisaoHumanaRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final Auditoria auditoria = mock(Auditoria.class);
    private final RevisaoService service = new RevisaoService(predicoes, revisoes, new Acesso(usuarios), RELOGIO, auditoria);
    private final Usuario titular = usuario(7, Perfil.ANALISTA);
    private final Usuario gestor = usuario(8, Perfil.GESTOR);
    private final Usuario terceiro = usuario(9, Perfil.ANALISTA);
    private final Predicao predicao = new Predicao();
    private final RevisaoHumana pendente = new RevisaoHumana();

    @BeforeEach
    void preparar() {
        ReflectionTestUtils.setField(predicao, "id", 15L);
        predicao.setUsuario(titular);
        ReflectionTestUtils.setField(pendente, "id", 20L);
        ReflectionTestUtils.setField(pendente, "criadoEm", AGORA);
        pendente.setPredicao(predicao);
        pendente.setSolicitadoPor(titular);
        pendente.setMotivo("Conferir resultado");
        when(usuarios.findByEmail(titular.getEmail())).thenReturn(Optional.of(titular));
        when(usuarios.findByEmail(gestor.getEmail())).thenReturn(Optional.of(gestor));
        when(usuarios.findByEmail(terceiro.getEmail())).thenReturn(Optional.of(terceiro));
    }

    @Test
    void titularSolicitaRevisaoERecebeStatusPendente() {
        when(predicoes.bloquear(15L)).thenReturn(Optional.of(predicao));
        when(revisoes.save(any(RevisaoHumana.class))).thenAnswer(invocacao -> {
            var solicitacao = invocacao.getArgument(0, RevisaoHumana.class);
            ReflectionTestUtils.setField(solicitacao, "id", 20L);
            ReflectionTestUtils.setField(solicitacao, "criadoEm", AGORA);
            return solicitacao;
        });
        assertThat(service.solicitar(titular.getEmail(), 15L, "  Conferir resultado  "))
                .isEqualTo(RevisaoResponse.de(pendente));
        verify(auditoria).registrar(REVISAO_SOLICITADA, 7L, 20L);
    }

    @Test
    void rejeitaDuplicidadeEPedidoPorTerceiroOuPredicaoAusente() {
        when(predicoes.bloquear(15L)).thenReturn(Optional.of(predicao));
        when(revisoes.existsByPredicaoId(15L)).thenReturn(true);
        comStatus(HttpStatus.CONFLICT, () -> service.solicitar(titular.getEmail(), 15L, "Conferir"));
        comStatus(HttpStatus.NOT_FOUND, () -> service.solicitar(terceiro.getEmail(), 15L, "Conferir"));
        comStatus(HttpStatus.NOT_FOUND, () -> service.solicitar(titular.getEmail(), 22L, "Conferir"));
        verify(revisoes, never()).save(any());
    }

    @Test
    void gestorListaTodasOuFiltraPorStatus() {
        var pagina = Pagina.requisicao(0, 20);
        when(revisoes.findAll(pagina)).thenReturn(new PageImpl<>(List.of(pendente)));
        when(revisoes.findByStatus(StatusRevisao.PENDENTE, pagina)).thenReturn(new PageImpl<>(List.of(pendente)));
        assertThat(service.listar(gestor.getEmail(), null, 0, 20).totalRegistros()).isEqualTo(1);
        assertThat(service.listar(gestor.getEmail(), StatusRevisao.PENDENTE, 0, 20).conteudo()).hasSize(1);
        comStatus(HttpStatus.FORBIDDEN, () -> service.listar(titular.getEmail(), null, 0, 20));
    }

    @Test
    void consultaSomenteRevisaoDePredicaoVisivel() {
        when(predicoes.findById(15L)).thenReturn(Optional.of(predicao));
        when(revisoes.findFirstByPredicaoIdOrderByCriadoEmDescIdDesc(15L)).thenReturn(Optional.of(pendente));
        assertThat(service.consultar(titular.getEmail(), 15L).id()).isEqualTo(20L);
        assertThat(service.consultar(gestor.getEmail(), 15L).id()).isEqualTo(20L);
        comStatus(HttpStatus.NOT_FOUND, () -> service.consultar(terceiro.getEmail(), 15L));
        comStatus(HttpStatus.NOT_FOUND, () -> service.consultar(gestor.getEmail(), 99L));
        when(revisoes.findFirstByPredicaoIdOrderByCriadoEmDescIdDesc(15L)).thenReturn(Optional.empty());
        comStatus(HttpStatus.NOT_FOUND, () -> service.consultar(titular.getEmail(), 15L));
    }

    @Test
    void gestorRegistraResultadoJustificativaEAutoriaUmaUnicaVez() {
        when(revisoes.bloquear(20L)).thenReturn(Optional.of(pendente));
        var resolvida = service.resolver(gestor.getEmail(), 20L, ResultadoRevisao.ALTERADA, "  Parecer  ");
        assertThat(resolvida.status()).isEqualTo(StatusRevisao.CONCLUIDA);
        assertThat(resolvida.resultado()).isEqualTo(ResultadoRevisao.ALTERADA);
        assertThat(resolvida.revisorId()).isEqualTo(8L);
        assertThat(resolvida.justificativa()).isEqualTo("Parecer");
        assertThat(resolvida.resolvidoEm()).isEqualTo(AGORA);
        assertThat(resolvida.prazoResolucao()).isEqualTo(AGORA.plusSeconds(15 * 24 * 60 * 60));
        comStatus(HttpStatus.CONFLICT, () -> service.resolver(gestor.getEmail(), 20L, ResultadoRevisao.MANTIDA, "Nova"));
        verify(auditoria).registrar(REVISAO_RESOLVIDA, 8L, 20L);
    }

    @Test
    void bloqueiaRevisorEnvolvidoEPerfisSemPermissao() {
        when(revisoes.bloquear(20L)).thenReturn(Optional.of(pendente));
        comStatus(HttpStatus.FORBIDDEN, () -> service.resolver(titular.getEmail(), 20L, ResultadoRevisao.MANTIDA, "Parecer"));
        comStatus(HttpStatus.NOT_FOUND, () -> service.resolver(gestor.getEmail(), 99L, ResultadoRevisao.MANTIDA, "Parecer"));
        predicao.setUsuario(gestor);
        comStatus(HttpStatus.FORBIDDEN, () -> service.resolver(gestor.getEmail(), 20L, ResultadoRevisao.MANTIDA, "Parecer"));
        predicao.setUsuario(titular);
        pendente.setSolicitadoPor(gestor);
        comStatus(HttpStatus.FORBIDDEN, () -> service.resolver(gestor.getEmail(), 20L, ResultadoRevisao.MANTIDA, "Parecer"));
        assertThat(pendente.getStatus()).isEqualTo(StatusRevisao.PENDENTE);
    }

    private void comStatus(HttpStatus status, ThrowingCallable operacao) {
        assertThat(catchThrowableOfType(operacao, ErroApi.class).status()).isEqualTo(status);
    }
}
