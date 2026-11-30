package tccapi.termo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RecusarTermoRequest(
        @Schema(example = "O nome do orientador está errado") @NotBlank @Size(max = TermoOficial.TAMANHO_MOTIVO)
                String motivo) {}
