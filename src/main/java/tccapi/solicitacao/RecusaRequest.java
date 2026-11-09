package tccapi.solicitacao;

import jakarta.validation.constraints.Size;

public record RecusaRequest(@Size(max = 500) String motivo) {}
