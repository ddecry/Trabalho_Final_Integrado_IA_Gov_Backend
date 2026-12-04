package br.edu.unifsa.inadimplencia_api.auditoria;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static br.edu.unifsa.inadimplencia_api.auditoria.Auditoria.Operacao.*;
import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class AuditoriaTest {
    @Test
    void registraLoginImediatamenteSemIdentificadorDeUmaTentativaInvalida(CapturedOutput saida) {
        new Auditoria().registrar(LOGIN_RECUSADO, null, null);
        assertThat(saida).contains("operacao=LOGIN_RECUSADO usuarioId=null registroId=null");
    }

    @Test
    void emiteOperacaoPersistidaSomenteAposCommit(CapturedOutput saida) {
        TransactionSynchronizationManager.initSynchronization();
        try {
            var auditoria = new Auditoria();
            auditoria.registrar(ANALISE_CRIADA, 1L, 2L);
            assertThat(saida).doesNotContain("operacao=ANALISE_CRIADA");
            var sincronizacoes = TransactionSynchronizationManager.getSynchronizations();
            assertThat(sincronizacoes).hasSize(1);
            sincronizacoes.forEach(TransactionSynchronization::afterCommit);
            assertThat(saida).contains("operacao=ANALISE_CRIADA usuarioId=1 registroId=2");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
