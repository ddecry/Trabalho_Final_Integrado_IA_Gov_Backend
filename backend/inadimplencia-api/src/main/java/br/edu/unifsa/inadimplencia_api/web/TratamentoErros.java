package br.edu.unifsa.inadimplencia_api.web;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;

@RestControllerAdvice
public class TratamentoErros {

    @ExceptionHandler(ErroApi.class)
    ResponseEntity<RespostaErro> erroDaAplicacao(ErroApi erro) {
        return ResponseEntity.status(erro.status()).body(new RespostaErro(erro.getMessage(), erro.campos()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<RespostaErro> camposInvalidos(MethodArgumentNotValidException erro) {
        var campos = new LinkedHashMap<String, String>();
        erro.getBindingResult().getFieldErrors()
                .forEach(campo -> campos.putIfAbsent(campo.getField(), campo.getDefaultMessage()));
        return ResponseEntity.unprocessableContent().body(new RespostaErro("Confira os campos da requisição.", campos));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<RespostaErro> jsonInvalido() {
        return ResponseEntity.badRequest().body(new RespostaErro("Envie um JSON válido com os campos e tipos documentados."));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<RespostaErro> parametroInvalido(MethodArgumentTypeMismatchException erro) {
        return ResponseEntity.badRequest().body(new RespostaErro("Valor inválido para o parâmetro " + erro.getName() + "."));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<RespostaErro> metodoNaoPermitido(HttpRequestMethodNotSupportedException erro) {
        return ResponseEntity.status(erro.getStatusCode()).headers(erro.getHeaders())
                .body(new RespostaErro("Método HTTP não permitido para este recurso."));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<RespostaErro> tipoNaoSuportado(HttpMediaTypeNotSupportedException erro) {
        return ResponseEntity.status(erro.getStatusCode()).headers(erro.getHeaders())
                .body(new RespostaErro("Tipo de conteúdo não aceito. Envie application/json."));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<RespostaErro> rotaInexistente() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new RespostaErro("Recurso não encontrado."));
    }

    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    ResponseEntity<RespostaErro> conflito() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new RespostaErro("A operação conflita com o estado atual do registro."));
    }
}
