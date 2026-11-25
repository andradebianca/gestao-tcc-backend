package tccapi.entrega;

import jakarta.validation.constraints.Size;

public record EntregaAvaliacaoRequest(
        @Size(max = 2000) String feedback) {}