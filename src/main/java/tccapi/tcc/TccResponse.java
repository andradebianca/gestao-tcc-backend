package tccapi.tcc;

import java.time.LocalDateTime;
import java.util.List;

public record TccResponse(
        Long id,
        String titulo,
        String descricao,
        String areaPesquisa,
        EtapaTcc etapa,
        StatusTcc status,
        ModalidadeTcc modalidade,
        boolean aceitaIngresso,
        LocalDateTime dataInicio,
        LocalDateTime dataFim,
        /* Quem criou; pode não estar mais no TCC. */
        Long criadorId,
        Long liderId,
        Long orientadorId,
        Long tccAnteriorId,
        /* Integrantes ativos. */
        List<ParticipanteResponse> participantes,
        boolean semIdeia) {

    public static TccResponse from(Tcc t) {
        return new TccResponse(
                t.getId(),
                t.getTitulo(),
                t.getDescricao(),
                t.getAreaPesquisa(), 
                t.getEtapa(),
                t.getStatus(),
                t.getModalidade(),
                t.isAceitaIngresso(),
                t.getDataInicio(),
                t.getDataFim(),
                t.getCriador().getId(),
                t.lider() != null ? t.lider().getId() : null,
                t.getOrientador() != null ? t.getOrientador().getId() : null,
                t.getTccAnterior() != null ? t.getTccAnterior().getId() : null,
                t.participantesAtivos().stream()
                        .map(p -> ParticipanteResponse.from(t, p))
                        .toList(),
                t.isSemIdeia());
    }
}
