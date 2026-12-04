package br.edu.unifsa.inadimplencia_api.predicao;

import br.edu.unifsa.inadimplencia_api.analise.AnaliseService;
import br.edu.unifsa.inadimplencia_api.modelo.ModeloClient;
import org.springframework.stereotype.Service;

@Service
public class PredicaoService {
    private final AnaliseService analises;
    private final ModeloClient modelo;
    private final HistoricoService historico;

    public PredicaoService(AnaliseService analises, ModeloClient modelo, HistoricoService historico) {
        this.analises = analises;
        this.modelo = modelo;
        this.historico = historico;
    }

    public PredicaoResponse executar(String email, Long id) {
        var entrada = analises.entradaParaPredicao(email, id);
        var resultado = modelo.prever(entrada.dados());
        return historico.gravar(entrada, resultado);
    }
}
