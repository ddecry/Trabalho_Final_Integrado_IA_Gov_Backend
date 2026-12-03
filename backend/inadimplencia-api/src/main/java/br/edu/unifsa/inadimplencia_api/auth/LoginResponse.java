package br.edu.unifsa.inadimplencia_api.auth;

public record LoginResponse(String token, String tipo, String perfil, long expiraEmSegundos) {
}
