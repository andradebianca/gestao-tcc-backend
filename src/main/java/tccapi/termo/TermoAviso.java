package tccapi.termo;

import tccapi.notificacao.TipoEvento;

/** Aviso em tempo real; sai só depois que a transação é confirmada. */
public record TermoAviso(Long destinatarioId, TipoEvento evento, Dados dados) {

    public record Dados(Long termoId, Long tccId, String tccTitulo, StatusTermo status) {}

    static TermoAviso de(TermoOficial termo, Long destinatarioId, TipoEvento evento) {
        return new TermoAviso(
                destinatarioId,
                evento,
                new Dados(termo.getId(), termo.getTcc().getId(), termo.getTcc().getTitulo(), termo.getStatus()));
    }
}
