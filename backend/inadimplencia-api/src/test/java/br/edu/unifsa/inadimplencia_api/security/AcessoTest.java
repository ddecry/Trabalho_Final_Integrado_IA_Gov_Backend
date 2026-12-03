package br.edu.unifsa.inadimplencia_api.security;

import br.edu.unifsa.inadimplencia_api.domain.Perfil;
import br.edu.unifsa.inadimplencia_api.repository.UsuarioRepository;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static br.edu.unifsa.inadimplencia_api.DadosTeste.usuario;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AcessoTest {
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final Acesso acesso = new Acesso(usuarios);

    @Test
    void recarregaUsuarioAtivoParaCadaOperacao() {
        var usuario = usuario(1, Perfil.ANALISTA);
        when(usuarios.findByEmail("analista")).thenReturn(Optional.of(usuario));
        assertThat(acesso.usuario("analista")).isSameAs(usuario);
        usuario.setAtivo(false);
        assertThat(catchThrowableOfType(() -> acesso.usuario("analista"), ErroApi.class).status())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(catchThrowableOfType(() -> acesso.usuario("ausente"), ErroApi.class).status())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void autorizaLeituraPropriaOuAmpliadaESeparaPermissaoDeGestor() {
        var analista = usuario(1, Perfil.ANALISTA);
        var gestor = usuario(2, Perfil.GESTOR);
        assertThatCode(() -> acesso.exigirLeitura(analista, 1L)).doesNotThrowAnyException();
        assertThatCode(() -> acesso.exigirLeitura(gestor, 1L)).doesNotThrowAnyException();
        assertThatCode(() -> acesso.exigirGestor(gestor)).doesNotThrowAnyException();
        assertThat(catchThrowableOfType(() -> acesso.exigirLeitura(analista, 2L), ErroApi.class).status())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(catchThrowableOfType(() -> acesso.exigirGestor(analista), ErroApi.class).status())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }
}
