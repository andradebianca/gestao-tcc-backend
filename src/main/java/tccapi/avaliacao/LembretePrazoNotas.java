package tccapi.avaliacao;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Lembrete diário, em tempo real, ao orientador que ainda tem nota para lançar numa avaliação que vence em até
 * {@value #DIAS} dias. Só alcança quem estiver conectado; o que não se perde é o campo {@code pendentes}.
 */
@Component
@RequiredArgsConstructor
public class LembretePrazoNotas {

    static final int DIAS = 3;

    private final AvaliacaoService service;

    @Scheduled(cron = "0 0 8 * * *", zone = "America/Sao_Paulo")
    public void lembrar() {
        service.lembrarPrazos(DIAS);
    }
}
