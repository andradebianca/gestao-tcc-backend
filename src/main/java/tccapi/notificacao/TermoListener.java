package tccapi.notificacao;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tccapi.termo.TermoAviso;

@Component
@RequiredArgsConstructor
public class TermoListener {

    private final Notificador notificador;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aoMudar(TermoAviso aviso) {
        notificador.enviar(aviso.destinatarioId(), aviso.evento(), aviso.dados());
    }
}
