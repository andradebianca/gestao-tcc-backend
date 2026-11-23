package tccapi.tarefa;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

/**
 * prazoInicial é opcional: se não vier, a tarefa começa no momento da criação.
 * exigirArquivo é opcional: se não vier, assume false (a entrega não precisa de arquivo).
 */
public record TarefaRequest(
        @NotNull Long tccId,
        @NotBlank @Size(max = 255) String titulo,
        @Size(max = 2000) String descricao,
        LocalDateTime prazoInicial,
        @NotNull @FutureOrPresent LocalDateTime prazoEntrega,
        boolean exigirArquivo,
        List<String> arquivoIds) {}