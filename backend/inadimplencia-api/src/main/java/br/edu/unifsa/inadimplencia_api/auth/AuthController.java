package br.edu.unifsa.inadimplencia_api.auth;

import br.edu.unifsa.inadimplencia_api.repository.UsuarioRepository;
import br.edu.unifsa.inadimplencia_api.security.JwtService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarios;
    private final JwtService jwtService;

    public AuthController(AuthenticationManager authenticationManager,
                          UsuarioRepository usuarios,
                          JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.usuarios = usuarios;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        try {
            // Confere e-mail e senha (BCrypt) usando o UsuarioDetailsService.
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(req.email(), req.senha()));
        } catch (AuthenticationException e) {
            // Mensagem unica de proposito: nao revela se o e-mail existe.
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou senha invalidos");
        }

        var usuario = usuarios.findByEmail(req.email()).orElseThrow();
        String token = jwtService.gerarToken(usuario.getEmail(), usuario.getPerfil());
        return new LoginResponse(token, "Bearer", usuario.getPerfil().name(),
                jwtService.getExpiracaoSegundos());
    }

    /** Util para testar o token: devolve quem esta logado e suas permissoes. */
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/me")
    public Map<String, Object> me(Authentication authentication) {
        return Map.of(
                "email", authentication.getName(),
                "permissoes", authentication.getAuthorities().stream()
                        .map(a -> a.getAuthority()).toList());
    }
}
