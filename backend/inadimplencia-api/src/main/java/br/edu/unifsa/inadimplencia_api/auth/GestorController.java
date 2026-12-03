package br.edu.unifsa.inadimplencia_api.auth;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Rota provisoria so para validar que /gestor/** exige o perfil GESTOR. Pode apagar depois. */
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/gestor")
public class GestorController {

    @GetMapping("/ping")
    public Map<String, String> ping() {
        return Map.of("mensagem", "acesso de gestor ok");
    }
}
