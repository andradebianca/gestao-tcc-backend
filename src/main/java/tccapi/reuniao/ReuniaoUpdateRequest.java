package tccapi.reuniao;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

/** Edição da reunião: o TCC não pode ser trocado. */
public record ReuniaoUpdateRequest(
        @NotBlank @Size(max = 255) String titulo,
        @JsonAlias("pauta") @Size(max = Reuniao.TAMANHO_PAUTA) String descricao,
        @NotNull @FutureOrPresent LocalDateTime dataHora,
        @JsonAlias({"local", "link"}) @NotBlank @Size(max = 500) String localOuLink) {}
