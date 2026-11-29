package tccapi.reuniao;

import java.time.LocalDateTime;

public record RegistroReuniaoResponse(
        Long id,
        Long reuniaoId,
        String ata,
        String observacoes,
        LocalDateTime realizadaEm,
        boolean alunoCompareceu,
        boolean orientadorCompareceu,
        String justificativaAluno,
        String justificativaOrientador,
        Long registradoPorId,
        String registradoPorNome) {

    public static RegistroReuniaoResponse from(RegistroReuniao r) {
        return new RegistroReuniaoResponse(
                r.getId(),
                r.getReuniao().getId(),
                r.getAta(),
                r.getObservacoes(),
                r.getRealizadaEm(),
                r.isAlunoCompareceu(),
                r.isOrientadorCompareceu(),
                r.getJustificativaAluno(),
                r.getJustificativaOrientador(),
                r.getRegistradoPor().getId(),
                r.getRegistradoPor().getNome());
    }
}
