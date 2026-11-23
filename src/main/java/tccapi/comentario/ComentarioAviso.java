package tccapi.comentario;

import tccapi.notificacao.TipoEvento;

/** Aviso em tempo real; sai só depois que a transação é confirmada. */
public record ComentarioAviso(Long destinatarioId, TipoEvento evento, Object dados) {

    /** Dados da remoção: só o necessário para tirar o comentário da tela, sem repetir o texto. */
    public record Removido(Long id, Long tccId, Long tarefaId) {}
}
