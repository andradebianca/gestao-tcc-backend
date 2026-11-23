package tccapi.comentario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ComentarioRequest(
        @NotNull Long tccId, @NotBlank @Size(max = Comentario.TAMANHO_MAXIMO) String texto, String arquivo, Long tarefaId) {}
