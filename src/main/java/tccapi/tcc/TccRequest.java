package tccapi.tcc;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record TccRequest(
        @NotBlank String titulo,
        String descricao,
        @NotNull EtapaTcc etapa,
        @NotNull ModalidadeTcc modalidade,
        String areaPesquisa,
        boolean aceitaIngresso,
        Long tccAnteriorId) {}
