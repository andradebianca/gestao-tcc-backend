package tccapi.aluno;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AlunoUpdateRequest(
        @NotBlank String nome,
        @NotBlank @Email String email,
        String img,
        @NotNull Long cursoId,
        String contato) {}
