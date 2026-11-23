package tccapi.comentario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Edição do comentário: só o texto muda, o TCC e o autor não podem ser trocados. */
public record ComentarioUpdateRequest(@NotBlank @Size(max = Comentario.TAMANHO_MAXIMO) String texto) {}
