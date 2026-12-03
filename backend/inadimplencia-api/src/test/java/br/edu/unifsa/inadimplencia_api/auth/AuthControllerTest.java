package br.edu.unifsa.inadimplencia_api.auth;

import br.edu.unifsa.inadimplencia_api.auditoria.Auditoria;
import br.edu.unifsa.inadimplencia_api.domain.Perfil;
import br.edu.unifsa.inadimplencia_api.repository.UsuarioRepository;
import br.edu.unifsa.inadimplencia_api.security.JwtService;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.Optional;

import static br.edu.unifsa.inadimplencia_api.DadosTeste.usuario;
import static br.edu.unifsa.inadimplencia_api.auditoria.Auditoria.Operacao.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthControllerTest {
    private final AuthenticationManager autenticador = mock(AuthenticationManager.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final JwtService jwt = mock(JwtService.class);
    private final Auditoria auditoria = mock(Auditoria.class);
    private final AuthController controller = new AuthController(autenticador, usuarios, jwt, auditoria);
    private final LoginRequest login = new LoginRequest("usuario1@test.local", "senha");

    @Test
    void respondeComTokenPerfilEValidadeParaContaAutenticada() {
        var gestor = usuario(1L, Perfil.GESTOR);
        when(usuarios.findByEmail(login.email())).thenReturn(Optional.of(gestor));
        when(jwt.gerarToken(login.email(), Perfil.GESTOR)).thenReturn("tokendoteste");
        when(jwt.getExpiracaoSegundos()).thenReturn(600L);
        assertThat(controller.login(login)).isEqualTo(new LoginResponse("tokendoteste", "Bearer", "GESTOR", 600L));
        verify(autenticador).authenticate(new UsernamePasswordAuthenticationToken(login.email(), login.senha()));
        verify(auditoria).registrar(LOGIN_ACEITO, 1L, null);
    }

    @Test
    void falhaDeCredenciaisNaoEmiteTokenNemIdentificaUsuarioNoLog() {
        when(autenticador.authenticate(any())).thenThrow(new BadCredentialsException("Não propagar"));
        var erro = catchThrowableOfType(() -> controller.login(login), ErroApi.class);
        assertThat(erro.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(erro.getMessage()).isEqualTo("E-mail ou senha inválidos.");
        verifyNoInteractions(jwt, usuarios);
        verify(auditoria).registrar(LOGIN_RECUSADO, null, null);
    }

    @Test
    void recusaUsuarioDesativadoEntreAutenticacaoEEmissaoDoToken() {
        var gestor = usuario(1L, Perfil.GESTOR);
        gestor.setAtivo(false);
        when(usuarios.findByEmail(login.email())).thenReturn(Optional.of(gestor));
        assertThat(catchThrowableOfType(() -> controller.login(login), ErroApi.class).status())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        verifyNoInteractions(jwt);
        verify(auditoria).registrar(LOGIN_RECUSADO, null, null);
    }
}
