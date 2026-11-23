package tccapi.timeline;

/**
 * Tipo de cada registro da linha do tempo do TCC.
 *
 * <p>Atenção: não confundir com {@code tccapi.notificacao.TipoEvento}, que são os eventos de notificação (SSE).
 */
public enum TipoEvento {
    COMENTARIO,
    REUNIAO,
    ARQUIVO,
    TAREFA,
    ALTERACAO,
    TERMO;
}
