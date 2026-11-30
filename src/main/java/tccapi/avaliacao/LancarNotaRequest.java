package tccapi.avaliacao;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record LancarNotaRequest(@NotNull BigDecimal nota, @Size(max = Nota.TAMANHO_COMENTARIO) String comentario) {}
