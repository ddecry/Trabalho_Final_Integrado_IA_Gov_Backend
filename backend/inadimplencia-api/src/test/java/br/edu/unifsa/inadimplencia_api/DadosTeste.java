package br.edu.unifsa.inadimplencia_api;

import br.edu.unifsa.inadimplencia_api.analise.AnaliseRequest;
import br.edu.unifsa.inadimplencia_api.domain.Perfil;
import br.edu.unifsa.inadimplencia_api.domain.Usuario;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

public final class DadosTeste {
    public static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();
    public static final Instant AGORA = Instant.parse("2026-12-03T12:00:00Z");
    public static final Clock RELOGIO = Clock.fixed(AGORA, ZoneOffset.UTC);

    private DadosTeste() {
    }

    public static ObjectNode dados() {
        return JSON.readTree(AnaliseRequest.EXEMPLO).withObjectProperty("dados");
    }

    public static Usuario usuario(long id, Perfil perfil) {
        var usuario = new Usuario();
        ReflectionTestUtils.setField(usuario, "id", id);
        usuario.setNome("Usuário " + id);
        usuario.setEmail("usuario" + id + "@test.local");
        usuario.setPerfil(perfil);
        usuario.setSenhaHash("hash");
        return usuario;
    }
}
