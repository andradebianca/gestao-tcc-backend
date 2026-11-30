package tccapi.avaliacao;

import java.time.LocalDate;
import tccapi.notificacao.TipoEvento;

/** Aviso em tempo real; sai só depois que a transação é confirmada. */
public record AvaliacaoAviso(Long destinatarioId, TipoEvento evento, Dados dados) {

    /**
     * @param tccId null nos avisos ao orientador que valem para vários TCCs.
     * @param pendentes só nos avisos ao orientador: quantos TCCs dele ainda estão sem nota.
     */
    public record Dados(
            Long avaliacaoId, String avaliacaoNome, LocalDate dataLimite, Long tccId, String tccTitulo, Integer pendentes) {}
}
