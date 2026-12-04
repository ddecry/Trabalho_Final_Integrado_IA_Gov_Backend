package br.edu.unifsa.inadimplencia_api.analise;

import br.edu.unifsa.inadimplencia_api.auditoria.Auditoria;
import br.edu.unifsa.inadimplencia_api.domain.Analise;
import br.edu.unifsa.inadimplencia_api.domain.Perfil;
import br.edu.unifsa.inadimplencia_api.domain.Usuario;
import br.edu.unifsa.inadimplencia_api.repository.AnaliseRepository;
import br.edu.unifsa.inadimplencia_api.repository.UsuarioRepository;
import br.edu.unifsa.inadimplencia_api.security.Acesso;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import br.edu.unifsa.inadimplencia_api.web.Pagina;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Optional;

import static br.edu.unifsa.inadimplencia_api.DadosTeste.*;
import static br.edu.unifsa.inadimplencia_api.auditoria.Auditoria.Operacao.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AnaliseServiceTest {
    private final AnaliseRepository analises = mock(AnaliseRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final Auditoria auditoria = mock(Auditoria.class);
    private final Usuario dono = usuario(1, Perfil.ANALISTA);
    private final Usuario outro = usuario(2, Perfil.ANALISTA);
    private final Usuario gestor = usuario(3, Perfil.GESTOR);
    private final Analise original = new Analise(dono, "Original", dados().toString(), null, AGORA.minusSeconds(20));
    private final AnaliseService service = new AnaliseService(analises, new Acesso(usuarios),
            new ValidacaoDados(JSON, RELOGIO), JSON, RELOGIO, auditoria);

    AnaliseServiceTest() throws Exception {
    }

    @BeforeEach
    void preparar() {
        ReflectionTestUtils.setField(original, "id", 10L);
        when(usuarios.findByEmail(dono.getEmail())).thenReturn(Optional.of(dono));
        when(usuarios.findByEmail(outro.getEmail())).thenReturn(Optional.of(outro));
        when(usuarios.findByEmail(gestor.getEmail())).thenReturn(Optional.of(gestor));
    }

    @Test
    void criaAnaliseDoUsuarioAutenticadoComAlertas() {
        when(analises.save(any(Analise.class))).thenAnswer(chamada -> {
            var resposta = chamada.getArgument(0, Analise.class);
            ReflectionTestUtils.setField(resposta, "id", 44L);
            return resposta;
        });
        var criada = service.criar(dono.getEmail(), pedido("   Nova análise  ", "2026-09"));
        assertThat(criada.id()).isEqualTo(44L);
        assertThat(criada.usuarioId()).isEqualTo(1L);
        assertThat(criada.titulo()).isEqualTo("Nova análise");
        assertThat(criada.criadoEm()).isEqualTo(AGORA);
        assertThat(criada.dados()).isEqualTo(dados());
        assertThat(criada.alertas()).containsExactly("Dados com 3 meses de atraso.");
        verify(auditoria).registrar(ANALISE_CRIADA, 1L, 44L);
    }

    @Test
    void rejeitaCriacaoInvalidaAntesDePersistir() {
        assertThatThrownBy(() -> service.criar(dono.getEmail(), new AnaliseRequest("Nova", null, new HashMap<>())))
                .isInstanceOf(ErroApi.class);
        verifyNoInteractions(analises, auditoria);
    }

    @Test
    void listaConformePerfil() {
        var pagina = Pagina.requisicao(0, 20);
        when(analises.findByUsuarioIdAndExcluidoEmIsNull(1L, pagina)).thenReturn(new PageImpl<>(List.of(original)));
        when(analises.findByExcluidoEmIsNull(pagina)).thenReturn(new PageImpl<>(List.of(original)));
        assertThat(service.listar(dono.getEmail(), 0, 20).conteudo()).hasSize(1);
        assertThat(service.listar(gestor.getEmail(), 0, 20).conteudo()).hasSize(1);
        verify(analises).findByUsuarioIdAndExcluidoEmIsNull(1L, pagina);
        verify(analises).findByExcluidoEmIsNull(pagina);
    }

    @Test
    void podeConsultarComoDonoOuGestorEProtegeContraOutroAnalista() {
        when(analises.findByIdAndExcluidoEmIsNull(10L)).thenReturn(Optional.of(original));
        assertThat(service.consultar(gestor.getEmail(), 10L).dados()).isEqualTo(dados());
        assertThat(service.consultar(dono.getEmail(), 10L).titulo()).isEqualTo("Original");
        naoEncontrada(() -> service.consultar(outro.getEmail(), 10L));
        naoEncontrada(() -> service.consultar(dono.getEmail(), 400L));
    }

    @Test
    void atualizaEArquivaSomenteComoProprietario() {
        when(analises.bloquearAtiva(10L)).thenReturn(Optional.of(original));
        naoEncontrada(() -> service.atualizar(gestor.getEmail(), 10L, pedido("Alterada", null)));
        naoEncontrada(() -> service.excluir(outro.getEmail(), 10L));
        naoEncontrada(() -> service.excluir(dono.getEmail(), 20L));
        assertThat(service.atualizar(dono.getEmail(), 10L, pedido("Alterada", null)).titulo()).isEqualTo("Alterada");
        assertThat(original.getCriadoEm()).isEqualTo(AGORA.minusSeconds(20));
        assertThat(original.getAtualizadoEm()).isEqualTo(AGORA);
        service.excluir(dono.getEmail(), 10L);
        assertThat(ReflectionTestUtils.getField(original, "excluidoEm")).isEqualTo(AGORA);
        verify(analises, never()).delete(any());
        verify(auditoria).registrar(ANALISE_ATUALIZADA, 1L, 10L);
        verify(auditoria).registrar(ANALISE_EXCLUIDA, 1L, 10L);
    }

    @Test
    void selecionaEntradaParaPredicaoSomenteParaODono() {
        when(analises.findByIdAndExcluidoEmIsNull(10L)).thenReturn(Optional.of(original));
        naoEncontrada(() -> service.entradaParaPredicao(gestor.getEmail(), 10L));
        assertThat(service.entradaParaPredicao(dono.getEmail(), 10L))
                .isEqualTo(new AnaliseService.EntradaPredicao(10L, 1L, null, dados(), List.of()));
    }

    private void naoEncontrada(ThrowingCallable operacao) {
        assertThat(catchThrowableOfType(operacao, ErroApi.class).status()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private AnaliseRequest pedido(String titulo, String mes) {
        var campos = new HashMap<String, tools.jackson.databind.JsonNode>();
        dados().properties().forEach(entrada -> campos.put(entrada.getKey(), entrada.getValue()));
        return new AnaliseRequest(titulo, mes, campos);
    }
}
