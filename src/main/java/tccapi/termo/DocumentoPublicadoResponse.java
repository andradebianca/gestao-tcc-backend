package tccapi.termo;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record DocumentoPublicadoResponse(
        Long id,
        String nome,
        String instrucoes,
        FinalidadeDocumento finalidade,
        PapelSignatario responsavel,
        LocalDate dataValidade,
        boolean vencido,
        boolean retirado,
        boolean temArquivoDupla,
        String criadoPorNome,
        LocalDateTime criadoEm,
        /* TCCs que ainda não assinaram ou enviaram. */
        long pendentes,
        /* TCCs que já assinaram ou enviaram. */
        long concluidos,
        long recusados) {}
