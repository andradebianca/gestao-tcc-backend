package tccapi.entrega;

import java.util.List;
import tccapi.comentario.ComentarioResponse;
import tccapi.tarefa.TarefaResponse;

/** entregas é null quando o aluno ainda não anexou nada. */
public record TarefaComEntregasResponse(
        TarefaResponse tarefa,
        List<EntregaResponse> entregas,
        List<ComentarioResponse> comentarios) {}