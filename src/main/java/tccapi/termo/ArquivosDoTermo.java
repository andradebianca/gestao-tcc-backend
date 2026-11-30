package tccapi.termo;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tccapi.shared.arquivos.ArquivosClient;

@Component
@RequiredArgsConstructor
public class ArquivosDoTermo {

    private static final Logger log = LoggerFactory.getLogger(ArquivosDoTermo.class);

    private final ArquivosClient arquivos;

    /** Apaga da API de arquivos o que foi enviado numa transação que acabou não sendo confirmada. */
    void apagarSeNaoConfirmar(String arquivoId) {
        aoTerminar(arquivoId, false);
    }

    /** Apaga um arquivo substituído, só depois que a troca está gravada. */
    void apagarSeConfirmar(String arquivoId) {
        aoTerminar(arquivoId, true);
    }

    private void aoTerminar(String arquivoId, boolean quandoConfirmada) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if ((status == STATUS_COMMITTED) == quandoConfirmada) {
                    try {
                        arquivos.apagar(arquivoId);
                    } catch (RuntimeException e) {
                        log.warn("Arquivo órfão na API de arquivos: {}", arquivoId, e);
                    }
                }
            }
        });
    }
}
