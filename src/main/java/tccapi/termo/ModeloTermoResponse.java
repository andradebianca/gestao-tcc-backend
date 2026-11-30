package tccapi.termo;

import java.time.LocalDateTime;
import java.util.List;
import tccapi.tcc.ModalidadeTcc;

public record ModeloTermoResponse(
        Long id,
        TipoTermo tipoTermo,
        ModalidadeTcc modalidade,
        String nome,
        boolean ativo,
        String criadoPorNome,
        LocalDateTime criadoEm,
        List<Documento> documentos) {

    public record Documento(
            Long id,
            String nome,
            String instrucoes,
            PapelSignatario responsavel,
            boolean obrigatorio,
            boolean temArquivo) {}

    public static ModeloTermoResponse de(ModeloTermo m) {
        return new ModeloTermoResponse(
                m.getId(),
                m.getTipoTermo(),
                m.getModalidade(),
                m.getNome(),
                m.isAtivo(),
                m.getCriadoPor().getNome(),
                m.getCriadoEm(),
                m.getDocumentos().stream()
                        .map(d -> new Documento(
                                d.getId(),
                                d.getNome(),
                                d.getInstrucoes(),
                                d.getResponsavel(),
                                d.isObrigatorio(),
                                d.getArquivoId() != null))
                        .toList());
    }
}
