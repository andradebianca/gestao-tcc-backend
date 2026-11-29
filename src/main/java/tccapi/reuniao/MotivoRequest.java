package tccapi.reuniao;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Motivo de recusa ou de cancelamento de uma reunião. */
public record MotivoRequest(@NotBlank @Size(max = Reuniao.TAMANHO_MOTIVO) String motivo) {}
