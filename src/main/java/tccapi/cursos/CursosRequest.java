package tccapi.cursos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CursosRequest(
        @NotBlank @Size(max = 120) String nome) {}

