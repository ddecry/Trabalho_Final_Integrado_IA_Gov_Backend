package br.edu.unifsa.inadimplencia_api.security;

import br.edu.unifsa.inadimplencia_api.domain.Perfil;
import br.edu.unifsa.inadimplencia_api.domain.Usuario;
import br.edu.unifsa.inadimplencia_api.repository.UsuarioRepository;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class Acesso {
    private final UsuarioRepository usuarios;

    public Acesso(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    public Usuario usuario(String email) {
        return usuarios.findByEmail(email).filter(Usuario::isAtivo)
                .orElseThrow(() -> new ErroApi(HttpStatus.UNAUTHORIZED, "Autenticação necessária."));
    }

    public void exigirProprietario(Usuario ator, Long proprietario) {
        if (!ator.getId().equals(proprietario)) {
            throw new ErroApi(HttpStatus.NOT_FOUND, "Registro não encontrado.");
        }
    }

    public void exigirLeitura(Usuario ator, Long proprietario) {
        if (!gestor(ator)) {
            exigirProprietario(ator, proprietario);
        }
    }

    public void exigirGestor(Usuario ator) {
        if (!gestor(ator)) {
            throw new ErroApi(HttpStatus.FORBIDDEN, "Acesso reservado ao gestor.");
        }
    }

    public boolean gestor(Usuario ator) {
        return ator.getPerfil() == Perfil.GESTOR;
    }
}
