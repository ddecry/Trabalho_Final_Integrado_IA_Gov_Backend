package br.edu.unifsa.inadimplencia_api.auditoria;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class Auditoria {
    private static final Logger LOG = LoggerFactory.getLogger(Auditoria.class);

    public enum Operacao {
        LOGIN_ACEITO, LOGIN_RECUSADO, ANALISE_CRIADA, ANALISE_ATUALIZADA, ANALISE_EXCLUIDA,
        PREDICAO_REGISTRADA, HISTORICO_CONSULTADO, REVISAO_SOLICITADA, REVISAO_RESOLVIDA, REVISOES_CONSULTADAS
    }

    public void registrar(Operacao operacao, Long usuarioId, Long registroId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    emitir(operacao, usuarioId, registroId);
                }
            });
            return;
        }
        emitir(operacao, usuarioId, registroId);
    }

    private void emitir(Operacao operacao, Long usuarioId, Long registroId) {
        LOG.info("auditoria operacao={} usuarioId={} registroId={}", operacao, usuarioId, registroId);
    }
}
