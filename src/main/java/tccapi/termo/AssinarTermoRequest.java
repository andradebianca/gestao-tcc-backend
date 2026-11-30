package tccapi.termo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AssinarTermoRequest(
        @Schema(description = "O usuário marcou que leu e concorda") @NotNull Boolean concordo,
        @Schema(description = "Senha de acesso de quem está assinando") @NotBlank String senha) {

    /** Para a senha nunca aparecer em log. */
    @Override
    public String toString() {
        return "AssinarTermoRequest[concordo=" + concordo + "]";
    }
}
