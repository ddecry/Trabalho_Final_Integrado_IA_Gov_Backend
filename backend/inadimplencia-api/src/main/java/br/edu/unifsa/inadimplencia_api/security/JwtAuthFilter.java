package br.edu.unifsa.inadimplencia_api.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Roda uma vez por requisicao: le o header "Authorization: Bearer <token>",
 * valida o token e, se estiver ok, marca a requisicao como autenticada.
 * Sem token valido, a requisicao segue anonima e a SecurityFilterChain barra (401).
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UsuarioDetailsService detailsService;

    public JwtAuthFilter(JwtService jwtService, UsuarioDetailsService detailsService) {
        this.jwtService = jwtService;
        this.detailsService = detailsService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {

            jwtService.extrairEmail(header.substring(7)).ifPresent(email -> {
                try {
                    // Busca o usuario no banco a cada requisicao: assim o perfil e o
                    // status "ativo" sao sempre os atuais, e nao os que estavam no token.
                    UserDetails usuario = detailsService.loadUserByUsername(email);
                    if (usuario.isEnabled()) {
                        var auth = new UsernamePasswordAuthenticationToken(
                                usuario, null, usuario.getAuthorities());
                        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    }
                } catch (UsernameNotFoundException ignorado) {
                    // usuario removido: segue sem autenticacao
                }
            });
        }

        chain.doFilter(request, response);
    }
}
