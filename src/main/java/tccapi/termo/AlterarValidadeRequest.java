package tccapi.termo;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record AlterarValidadeRequest(@NotNull LocalDate dataValidade) {}
