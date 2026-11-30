package tccapi.termo;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tccapi.tcc.StatusTcc;

/**
 * Lembrete diário de documento vencido, em tempo real. Só alcança quem estiver conectado; o alerta que não se
 * perde é o campo {@code vencido} dos termos.
 */
@Component
@RequiredArgsConstructor
public class AlertaVencidos {

    private final TermoOficialRepository termos;
    private final AvisosTermo avisos;

    @Scheduled(cron = "0 0 8 * * *", zone = "America/Sao_Paulo")
    @Transactional(readOnly = true)
    public void avisar() {
        termos.buscarVencidos(DocumentoPublicado.hoje(), StatusTermo.PENDENTE_ASSINATURA, StatusTcc.EM_ANDAMENTO)
                .forEach(avisos::avisarVencido);
    }
}
