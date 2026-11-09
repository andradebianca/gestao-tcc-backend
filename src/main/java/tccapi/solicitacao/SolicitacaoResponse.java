package tccapi.solicitacao;

import java.time.LocalDateTime;

public record SolicitacaoResponse(
        Long id,
        Long tccId,
        String tccTitulo,
        TipoSolicitacao tipo,
        StatusSolicitacao status,
        Long solicitanteId,
        String solicitanteNome,
        Long destinatarioId,
        String destinatarioNome,
        String mensagem,
        String motivoRejeicao,
        LocalDateTime dataCriacao,
        LocalDateTime dataResposta) {
    public static SolicitacaoResponse de(Solicitacao s) {
        return new SolicitacaoResponse(
                s.getId(),
                s.getTcc() == null ? null : s.getTcc().getId(),
                s.getTcc() == null ? null : s.getTcc().getTitulo(),
                s.getTipo(),
                s.getStatus(),
                s.getSolicitante().getId(),
                s.getSolicitante().getNome(),
                s.getDestinatario().getId(),
                s.getDestinatario().getNome(),
                s.getMensagem(),
                s.getMotivoRejeicao(),
                s.getDataCriacao(),
                s.getDataResposta());
    }
}
