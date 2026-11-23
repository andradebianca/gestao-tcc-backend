package tccapi.timeline;

import java.time.LocalDateTime;
import tccapi.comentario.Comentario;
import tccapi.comentario.ComentarioResponse;
import tccapi.tarefa.Tarefa;
import tccapi.tarefa.TarefaResponse;

public record TimelineResponse(
        Long id,
        TipoEvento tipo,
        Long autorId,
        String autorNome,
        LocalDateTime dataEvento,
        Object detalhes) {

    public static TimelineResponse from(Timeline r) {
        return new TimelineResponse(
                r.getId(),
                r.getTipo(),
                r.getAutor().getId(),
                r.getAutor().getNome(),
                r.getDataEvento(),
                detalhesDe(r));
    }

    private static Object detalhesDe(Timeline r) {
        if (r instanceof Comentario c) {
            return ComentarioResponse.from(c);
        }
        if (r instanceof Tarefa t) {
            return TarefaResponse.from(t);
        }
        if (r instanceof Alteracao a) {
            return AlteracaoResponse.from(a);
        }
        return null; // adicione os outros eventos aqui
    }
}