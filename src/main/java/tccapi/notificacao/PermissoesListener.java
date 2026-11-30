package tccapi.notificacao;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tccapi.tcc.PermissoesAviso;

@Component
@RequiredArgsConstructor
public class PermissoesListener {

    private final Notificador notificador;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aoMudar(PermissoesAviso aviso) {
        notificador.enviar(aviso.destinatarioId(), TipoEvento.PERMISSOES_ALTERADAS, aviso.dados());
    }
}
