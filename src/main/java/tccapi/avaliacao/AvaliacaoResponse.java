package tccapi.avaliacao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import tccapi.tcc.EtapaTcc;

/**
 * @param lancadas TCCs com nota. Para o administrador, todos; para o orientador, só os dele; para o aluno, null.
 * @param pendentes TCCs em andamento da etapa ainda sem nota, no mesmo recorte de {@code lancadas}.
 */
public record AvaliacaoResponse(
        Long id,
        String nome,
        String instrucoes,
        EtapaTcc etapa,
        LocalDate dataLimite,
        boolean prazoEncerrado,
        BigDecimal notaMaxima,
        boolean retirada,
        String criadoPorNome,
        LocalDateTime criadoEm,
        Long lancadas,
        Long pendentes) {}
