package tccapi.reuniao;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

/** realizadaEm é opcional: se não vier, assume a data/hora marcada da reunião. */
public record RegistroReuniaoRequest(
        @NotBlank @Size(max = RegistroReuniao.TAMANHO_ATA) String ata,
        @Size(max = RegistroReuniao.TAMANHO_TEXTO) String observacoes,
        @PastOrPresent LocalDateTime realizadaEm,
        @NotNull Boolean alunoCompareceu,
        @NotNull Boolean orientadorCompareceu,
        @Size(max = RegistroReuniao.TAMANHO_TEXTO) String justificativaAluno,
        @Size(max = RegistroReuniao.TAMANHO_TEXTO) String justificativaOrientador) {}
