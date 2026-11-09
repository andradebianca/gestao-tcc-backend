package tccapi.solicitacao;

/**
 * Aviso em tempo real; sai só depois que a transação é confirmada.
 *
 * @param destinatarioId quem precisa agir: o convidado ou, num pedido de ingresso, o líder atual.
 */
public record SolicitacaoAviso(Long destinatarioId, SolicitacaoResponse solicitacao) {}
