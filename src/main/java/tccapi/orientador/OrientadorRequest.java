package tccapi.orientador;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record OrientadorRequest(
        @NotBlank @Size(min = 8) String senha,
        @NotBlank String nome,
        @NotBlank @Email String email,
        String img,
        @NotEmpty List<String> areasAtuacao,
        PerfilAceitacao perfilAceito,
        String descricao,
        @NotNull Boolean aceitaOrientados,
        String contato) {}
