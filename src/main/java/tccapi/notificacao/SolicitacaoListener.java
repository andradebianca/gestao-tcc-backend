package tccapi.notificacao;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tccapi.solicitacao.SolicitacaoAviso;
import tccapi.solicitacao.SolicitacaoResponse;

@Component
@RequiredArgsConstructor
public class SolicitacaoListener {

    private final Notificador notificador;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aoMudar(SolicitacaoAviso aviso) {
        SolicitacaoResponse r = aviso.solicitacao();
        switch (r.status()) {
            case CRIADA, PENDENTE -> enviar(aviso, TipoEvento.SOLICITACAO_RECEBIDA);
            case ACEITA -> notificador.enviar(r.solicitanteId(), TipoEvento.SOLICITACAO_ACEITA, r);
            case RECUSADA -> notificador.enviar(r.solicitanteId(), TipoEvento.SOLICITACAO_RECUSADA, r);
            case CANCELADA -> enviar(aviso, TipoEvento.SOLICITACAO_CANCELADA);
        }
    }

    private void enviar(SolicitacaoAviso aviso, TipoEvento evento) {
        notificador.enviar(aviso.destinatarioId(), evento, aviso.solicitacao());
    }
}
