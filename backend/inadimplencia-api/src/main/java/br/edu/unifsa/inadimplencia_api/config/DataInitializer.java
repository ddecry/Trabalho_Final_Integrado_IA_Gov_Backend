package br.edu.unifsa.inadimplencia_api.config;

import br.edu.unifsa.inadimplencia_api.domain.Perfil;
import br.edu.unifsa.inadimplencia_api.domain.Usuario;
import br.edu.unifsa.inadimplencia_api.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Cria um gestor e um analista na primeira execucao, so para poder testar o login. */
@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner criarUsuariosIniciais(
            UsuarioRepository repo,
            PasswordEncoder encoder,
            @Value("${app.seed.gestor-email}") String gestorEmail,
            @Value("${app.seed.gestor-senha}") String gestorSenha,
            @Value("${app.seed.analista-email}") String analistaEmail,
            @Value("${app.seed.analista-senha}") String analistaSenha) {

        return args -> {
            if (gestorSenha.isBlank() && analistaSenha.isBlank()) {
                return;
            }
            requireSeedPassword("SEED_GESTOR_SENHA", gestorSenha);
            requireSeedPassword("SEED_ANALISTA_SENHA", analistaSenha);
            if (gestorEmail.equalsIgnoreCase(analistaEmail)) {
                throw new IllegalStateException("Use e-mails distintos para gestor e analista.");
            }
            criarSeNaoExistir(repo, encoder, "Gestor", gestorEmail, gestorSenha, Perfil.GESTOR);
            criarSeNaoExistir(repo, encoder, "Analista", analistaEmail, analistaSenha, Perfil.ANALISTA);
        };
    }

    private void requireSeedPassword(String variableName, String password) {
        if (password.isBlank()) {
            throw new IllegalStateException(variableName + " precisa ser definida no ambiente");
        }
    }

    private void criarSeNaoExistir(UsuarioRepository repo, PasswordEncoder encoder,
                                   String nome, String email, String senha, Perfil perfil) {
        if (repo.existsByEmail(email)) return;
        Usuario u = new Usuario();
        u.setNome(nome);
        u.setEmail(email);
        u.setSenhaHash(encoder.encode(senha));
        u.setPerfil(perfil);
        repo.save(u);
    }
}
