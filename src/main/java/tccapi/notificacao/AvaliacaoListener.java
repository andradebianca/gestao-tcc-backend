package tccapi.notificacao;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tccapi.avaliacao.AvaliacaoAviso;

@Component
@RequiredArgsConstructor
public class AvaliacaoListener {

    private final Notificador notificador;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aoMudar(AvaliacaoAviso aviso) {
        notificador.enviar(aviso.destinatarioId(), aviso.evento(), aviso.dados());
    }
}
