package tccapi.tarefa;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record TarefaOrientadorResponse(
        @JsonUnwrapped TarefaResponse tarefa,
        String tccTitulo,
        boolean exigirArquivo,
        boolean devolvida,
        Long entregaId,            // null se não houver entrega
        LocalDateTime dataEnvio    // null se não houver entrega
) {}
