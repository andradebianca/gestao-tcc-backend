package tccapi.entrega;

import java.util.List;
import jakarta.validation.constraints.Size;

public record EntregaRequest(
        @Size(max = 500) String observacao,
        List<String> arquivoIds) {}