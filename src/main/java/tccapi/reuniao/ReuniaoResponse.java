package tccapi.reuniao;

import java.time.LocalDateTime;

public record ReuniaoResponse(
        Long id,
        Long tccId,
        String tccTitulo,
        Long autorId,
        String autorNome,
        String titulo,
        String descricao,
        LocalDateTime dataHora,
        String localOuLink,
        StatusReuniao status,
        String motivoCancelamento,
        String motivoRecusa,
        LocalDateTime dataEvento) {

    public static ReuniaoResponse from(Reuniao r) {
        return new ReuniaoResponse(
                r.getId(),
                r.getTcc().getId(),
                r.getTcc().getTitulo(),
                r.getAutor().getId(),
                r.getAutor().getNome(),
                r.getTitulo(),
                r.getPauta(),
                r.getDataHora(),
                r.getLocalOuLink(),
                r.getStatus(),
                r.getMotivoCancelamento(),
                r.getMotivoRecusa(),
                r.getDataEvento());
    }
}
