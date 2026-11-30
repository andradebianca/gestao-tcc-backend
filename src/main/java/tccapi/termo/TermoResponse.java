package tccapi.termo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import tccapi.tcc.ModalidadeTcc;

/** Visão de quem participa do TCC: sem IP nem hashes. */
public record TermoResponse(
        Long id,
        Long tccId,
        String tccTitulo,
        TipoTermo tipoTermo,
        /* Nome para exibir. */
        String titulo,
        FinalidadeDocumento finalidade,
        /* null no termo de compromisso. */
        Long publicacaoId,
        LocalDate dataValidade,
        /* Passou da validade sem ser concluído: mostrar alerta. */
        boolean vencido,
        StatusTermo status,
        ModalidadeTcc modalidade,
        boolean temArquivo,
        LocalDateTime dataAbertura,
        Long termoAnteriorId,
        String motivoEncerramento,
        LocalDateTime dataEncerramento,
        /* Quem precisa assinar agora; null se ninguém. */
        Long vezDeId,
        List<Assinatura> assinaturas,
        List<Documento> documentos) {

    public record Assinatura(
            int ordem,
            PapelSignatario papel,
            Long signatarioId,
            String nome,
            StatusAssinatura status,
            LocalDateTime dataResposta,
            String codigo) {}

    public record Documento(
            Long id,
            String nome,
            String instrucoes,
            PapelSignatario responsavel,
            boolean obrigatorio,
            boolean enviado,
            boolean temArquivoParaPreencher,
            String enviadoPorNome,
            LocalDateTime dataEnvio) {}

    public static TermoResponse de(TermoOficial t) {
        return new TermoResponse(
                t.getId(),
                t.getTcc().getId(),
                t.getTcc().getTitulo(),
                t.getTipoTermo(),
                t.getPublicacao() == null
                        ? "Termo de compromisso"
                        : t.getPublicacao().getNome(),
                t.pedeAssinatura() ? FinalidadeDocumento.ASSINATURA : FinalidadeDocumento.ENVIO,
                t.getPublicacao() == null ? null : t.getPublicacao().getId(),
                t.getPublicacao() == null ? null : t.getPublicacao().getDataValidade(),
                t.vencido(),
                t.getStatus(),
                t.getModalidade(),
                t.temArquivo(),
                t.getDataEvento(),
                t.getTermoAnterior() == null ? null : t.getTermoAnterior().getId(),
                t.getMotivoEncerramento(),
                t.getDataEncerramento(),
                !t.temArquivo()
                        ? null
                        : t.proximaAssinatura()
                                .map(a -> a.getSignatario().getId())
                                .orElse(null),
                t.getAssinaturas().stream()
                        .map(a -> new Assinatura(
                                a.getOrdem(),
                                a.getPapel(),
                                a.getSignatario().getId(),
                                a.getSignatario().getNome(),
                                a.getStatus(),
                                a.getDataResposta(),
                                a.getCodigo()))
                        .toList(),
                t.getDocumentos().stream()
                        .map(d -> new Documento(
                                d.getId(),
                                d.getNome(),
                                d.getInstrucoes(),
                                d.getResponsavel(),
                                d.isObrigatorio(),
                                d.getArquivoId() != null,
                                d.getArquivoModeloId() != null,
                                d.getEnviadoPor() == null
                                        ? null
                                        : d.getEnviadoPor().getNome(),
                                d.getDataEnvio()))
                        .toList());
    }
}
