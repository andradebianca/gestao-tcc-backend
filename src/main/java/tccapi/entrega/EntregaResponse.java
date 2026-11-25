package tccapi.entrega;

import java.time.LocalDateTime;
import java.util.List;

public record EntregaResponse(
        Long id,
        Long tarefaId,
        LocalDateTime dataEnvio,
        String observacao,
        List<String> arquivoIds,
        String feedbackOrientador,
        Long avaliadoPorId,
        LocalDateTime avaliadaEm) {

    public static EntregaResponse from(Entrega e) {
        return new EntregaResponse(
                e.getId(),
                e.getTarefa().getId(),
                e.getDataEnvio(),
                e.getObservacao(),
                List.copyOf(e.getArquivoIds()),
                e.getFeedbackOrientador(),
                e.getAvaliadoPor() != null ? e.getAvaliadoPor().getId() : null,
                e.getAvaliadaEm());
    }
}