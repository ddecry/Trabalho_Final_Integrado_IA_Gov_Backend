package br.edu.unifsa.inadimplencia_api.security;

import br.edu.unifsa.inadimplencia_api.domain.Perfil;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.*;

class JwtServiceTest {
    private static final String SEGREDO = "segredo-de-teste-dedicado-com-32-bytes";
    private final JwtService jwt = new JwtService(SEGREDO, 10);

    @Test
    void emiteJwtComIdentidadePerfilEValidade() {
        var token = jwt.gerarToken("usuario@test.local", Perfil.ANALISTA);
        assertThat(jwt.extrairEmail(token)).contains("usuario@test.local");
        assertThat(jwt.getExpiracaoSegundos()).isEqualTo(600);
        var chave = Keys.hmacShaKeyFor(SEGREDO.getBytes(StandardCharsets.UTF_8));
        var claims = Jwts.parser().verifyWith(chave).build().parseSignedClaims(token).getPayload();
        assertThat(claims.get("perfil")).isEqualTo("ANALISTA");
        assertThat(claims.getExpiration().getTime() - claims.getIssuedAt().getTime()).isEqualTo(600_000);
    }

    @Test
    void ignoraJwtExpiradoOuDeOutraChaveEValoresInvalidos() {
        var expirado = Jwts.builder().subject("usuario@test.local")
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(SEGREDO.getBytes(StandardCharsets.UTF_8))).compact();
        var outro = new JwtService("outro-segredo-dedicado-maior-que-32-bytes", 10);
        assertThat(jwt.extrairEmail(outro.gerarToken("usuario@test.local", Perfil.GESTOR))).isEmpty();
        assertThat(jwt.extrairEmail(expirado)).isEmpty();
        assertThat(jwt.extrairEmail("abc")).isEmpty();
        assertThat(jwt.extrairEmail("")).isEmpty();
    }

    @Test
    void validaConfiguracaoDeAssinaturaEExpiracao() {
        assertThatIllegalStateException().isThrownBy(() -> new JwtService("curto", 60));
        assertThatIllegalStateException().isThrownBy(() -> new JwtService(SEGREDO, 0));
    }
}
