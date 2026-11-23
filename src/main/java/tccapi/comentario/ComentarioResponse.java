package tccapi.comentario;

import java.time.LocalDateTime;

public record ComentarioResponse(
        Long id,
        Long tccId,
        Long autorId,
        String autorNome,
        String texto,
        LocalDateTime dataEvento,
        String arquivo,
        Long tarefaId) {

    public static ComentarioResponse from(Comentario c) {
        return new ComentarioResponse(
                c.getId(),
                c.getTcc().getId(),
                c.getAutor().getId(),
                c.getAutor().getNome(),
                c.getTexto(),
                c.getDataEvento(),
                c.getArquivo(),
                c.getTarefaId());
    }
}