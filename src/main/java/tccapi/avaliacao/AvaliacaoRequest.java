package tccapi.avaliacao;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import tccapi.tcc.EtapaTcc;

/** @param notaMaxima opcional; sem ela, 10. */
public record AvaliacaoRequest(
        @NotBlank @Size(max = 255) String nome,
        @Size(max = 500) String instrucoes,
        @NotNull EtapaTcc etapa,
        @NotNull LocalDate dataLimite,
        @DecimalMin(value = "0", inclusive = false) @DecimalMax("1000") BigDecimal notaMaxima) {}
