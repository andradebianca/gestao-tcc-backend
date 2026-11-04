package tccapi.aluno;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AlunoRequest(
        @NotBlank @Size(min = 8) String senha,
        @NotBlank String nome,
        @NotBlank @Email String email,
        String img,
        @NotNull @Positive Integer matricula,
        @NotNull Long cursoId,
        String contato) {}
