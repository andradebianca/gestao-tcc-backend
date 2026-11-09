package tccapi.tcc;

import jakarta.validation.constraints.NotBlank;

/** modalidade é opcional: sem ela, não muda. */
public record TccUpdateRequest(
        @NotBlank String titulo, String areaPesquisa, String descricao, ModalidadeTcc modalidade) {}
