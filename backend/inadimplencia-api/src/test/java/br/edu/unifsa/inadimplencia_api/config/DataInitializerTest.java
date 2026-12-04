package br.edu.unifsa.inadimplencia_api.config;

import br.edu.unifsa.inadimplencia_api.domain.Perfil;
import br.edu.unifsa.inadimplencia_api.domain.Usuario;
import br.edu.unifsa.inadimplencia_api.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class DataInitializerTest {
    private final DataInitializer initializer = new DataInitializer();
    private final UsuarioRepository repo = mock(UsuarioRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Test
    void naoCriaContasSemConfiguracaoDeSeed() throws Exception {
        initializer.criarUsuariosIniciais(repo, encoder, "gestor@test.local", "", "a@test.local", "").run();
        verifyNoInteractions(repo);
    }

    @Test
    void exigeConfiguracaoCompletaEEmailsDistintos() {
        assertThatIllegalStateException().isThrownBy(() -> initializer.criarUsuariosIniciais(repo, encoder,
                "gestor@test.local", "", "a@test.local", "senha").run());
        assertThatIllegalStateException().isThrownBy(() -> initializer.criarUsuariosIniciais(repo, encoder,
                "gestor@test.local", "senha", "a@test.local", "").run());
        assertThatIllegalStateException().isThrownBy(() -> initializer.criarUsuariosIniciais(repo, encoder,
                "a@test.local", "senha", "A@test.local", "senha").run());
        verifyNoInteractions(repo);
    }

    @Test
    void criaContasComBcryptEMantemContasExistentes() throws Exception {
        var seed = initializer.criarUsuariosIniciais(repo, encoder, "gestor@test.local", "senha G", "a@test.local", "senha A");
        seed.run();
        when(repo.existsByEmail(anyString())).thenReturn(true);
        seed.run();
        var contas = ArgumentCaptor.forClass(Usuario.class);
        verify(repo, times(2)).save(contas.capture());
        assertThat(contas.getAllValues()).extracting(Usuario::getPerfil).containsExactly(Perfil.GESTOR, Perfil.ANALISTA);
        assertThat(encoder.matches("senha G", contas.getAllValues().getFirst().getSenhaHash())).isTrue();
        assertThat(encoder.matches("senha A", contas.getAllValues().getLast().getSenhaHash())).isTrue();
    }
}
