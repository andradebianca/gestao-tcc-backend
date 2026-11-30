package tccapi.avaliacao;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import tccapi.tcc.StatusTcc;

/** Uma linha da planilha de notas de uma avaliação. {@code nota} null = ainda não lançada. */
public record NotaTccResponse(
        Long avaliacaoId,
        Long tccId,
        String tccTitulo,
        StatusTcc tccStatus,
        List<String> alunos,
        Long orientadorId,
        String orientadorNome,
        BigDecimal nota,
        BigDecimal notaMaxima,
        String comentario,
        LocalDateTime lancadaEm,
        LocalDateTime atualizadaEm) {}
