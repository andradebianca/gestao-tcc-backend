package tccapi.avaliacao;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record AlterarPrazoRequest(@NotNull LocalDate dataLimite) {}
