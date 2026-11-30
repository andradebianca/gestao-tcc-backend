package tccapi.avaliacao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import tccapi.tcc.EtapaTcc;

/** O que o aluno vê: cada avaliação da etapa do TCC e a nota, se já lançada ({@code nota} null = pendente). */
public record NotaDoTccResponse(
        Long avaliacaoId,
        String avaliacaoNome,
        String instrucoes,
        EtapaTcc etapa,
        LocalDate dataLimite,
        boolean prazoEncerrado,
        BigDecimal notaMaxima,
        BigDecimal nota,
        String comentario,
        String lancadaPorNome,
        LocalDateTime lancadaEm,
        LocalDateTime atualizadaEm) {}
