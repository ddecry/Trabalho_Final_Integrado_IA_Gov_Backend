package br.edu.unifsa.inadimplencia_api.auth;

import br.edu.unifsa.inadimplencia_api.auditoria.Auditoria;
import br.edu.unifsa.inadimplencia_api.domain.Usuario;
import br.edu.unifsa.inadimplencia_api.repository.UsuarioRepository;
import br.edu.unifsa.inadimplencia_api.security.JwtService;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarios;
    private final JwtService jwtService;
    private final Auditoria auditoria;

    public AuthController(AuthenticationManager authenticationManager,
                          UsuarioRepository usuarios,
                          JwtService jwtService, Auditoria auditoria) {
        this.authenticationManager = authenticationManager;
        this.usuarios = usuarios;
        this.jwtService = jwtService;
        this.auditoria = auditoria;
    }

    @PostMapping("/login")
    @Operation(summary = "Autentica um usuário ativo e emite um JWT")
    @ApiResponse(responseCode = "401", description = "Credenciais inválidas")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        Usuario usuario;
        try {
            // Confere e-mail e senha (BCrypt) usando o UsuarioDetailsService.
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(req.email(), req.senha()));
            usuario = usuarios.findByEmail(req.email()).filter(Usuario::isAtivo)
                    .orElseThrow(() -> new UsernameNotFoundException("Conta indisponível"));
        } catch (AuthenticationException e) {
            // Mensagem unica de proposito: nao revela se o e-mail existe.
            auditoria.registrar(Auditoria.Operacao.LOGIN_RECUSADO, null, null);
            throw new ErroApi(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos.");
        }

        String token = jwtService.gerarToken(usuario.getEmail(), usuario.getPerfil());
        auditoria.registrar(Auditoria.Operacao.LOGIN_ACEITO, usuario.getId(), null);
        return new LoginResponse(token, "Bearer", usuario.getPerfil().name(),
                jwtService.getExpiracaoSegundos());
    }

    /** Util para testar o token: devolve quem esta logado e suas permissoes. */
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/me")
    @Operation(summary = "Consulta a identidade e as permissões da sessão")
    public Map<String, Object> me(Authentication authentication) {
        return Map.of(
                "email", authentication.getName(),
                "permissoes", authentication.getAuthorities().stream()
                        .map(a -> a.getAuthority()).toList());
    }
}
