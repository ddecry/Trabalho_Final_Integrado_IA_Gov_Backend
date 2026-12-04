package br.edu.unifsa.inadimplencia_api.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class JwtAuthFilterTest {
    private final JwtService jwt = mock(JwtService.class);
    private final UsuarioDetailsService detalhes = mock(UsuarioDetailsService.class);
    private final JwtAuthFilter filtro = new JwtAuthFilter(jwt, detalhes);
    private final String email = "analista@test.local";

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void autenticaComPapelAtualDoUsuario() throws Exception {
        when(jwt.extrairEmail("valido")).thenReturn(Optional.of(email));
        when(detalhes.loadUserByUsername(email))
                .thenReturn(User.withUsername(email).password("hash").roles("GESTOR").build());
        executar("Bearer valido");
        var auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth.isAuthenticated()).isTrue();
        assertThat(auth.getName()).isEqualTo(email);
        assertThat(auth.getAuthorities()).singleElement().satisfies(papel ->
                assertThat(papel.getAuthority()).isEqualTo("ROLE_GESTOR"));
    }

    @Test
    void ignoraUsuarioRemovidoEDesativado() throws Exception {
        when(jwt.extrairEmail("valido")).thenReturn(Optional.of(email));
        when(detalhes.loadUserByUsername(email)).thenThrow(new UsernameNotFoundException("Removido"))
                .thenReturn(User.withUsername(email).password("hash").roles("ANALISTA").disabled(true).build());
        executar("Bearer valido");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        executar("Bearer valido");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void ignoraCabecalhosIncompativeisEContextoJaAutenticado() throws Exception {
        executar("Basic credenciais");
        executar(null);
        var contexto = UsernamePasswordAuthenticationToken.authenticated(email, "anterior", java.util.List.of());
        SecurityContextHolder.getContext().setAuthentication(contexto);
        executar("Bearer valido");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(contexto);
        verifyNoInteractions(jwt, detalhes);
    }

    private void executar(String authorization) throws Exception {
        var req = new MockHttpServletRequest("GET", "/analises");
        if (authorization != null) {
            req.addHeader("Authorization", authorization);
        }
        var chain = new MockFilterChain();
        filtro.doFilter(req, new MockHttpServletResponse(), chain);
        assertThat(chain.getRequest()).isSameAs(req);
    }
}
