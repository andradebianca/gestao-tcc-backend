package tccapi.solicitacao;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SolicitacaoRequest(
        @Schema(
                description = "Id do TCC alvo. Omita em ORIENTACAO e PARTICIPACAO para usar a situação atual do aluno,"
                        + " mesmo sem TCC; obrigatório em INGRESSO",
                example = "3")
        Long tccId,

        @Schema(description = "Tipo da solicitação", example = "PARTICIPACAO")
        @NotNull TipoSolicitacao tipo,

        @Schema(description = "Id de quem vai receber: o convidado ou o dono do TCC", example = "8")
        @NotNull Long destinatarioId,

        @Schema(description = "Mensagem opcional para o destinatário", example = "Vamos fazer o TCC juntos?")
        @Size(max = 500) String mensagem) {}