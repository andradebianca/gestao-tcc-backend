package tccapi.tarefa;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

/** Edição da tarefa: o TCC e o autor não podem ser trocados; o status muda pelos endpoints próprios. */
public record TarefaUpdateRequest(
        @NotBlank @Size(max = 255) String titulo,
        @Size(max = 2000) String descricao,
        LocalDateTime prazoInicial,
        @NotNull LocalDateTime prazoEntrega,
        List<String> arquivoIds) {}
