package tccapi.shared.arquivos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;

/** Link que abre o arquivo sem API key por tempo limitado. Não guardar em banco nem em log. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LinkTemporario(String urlTemporaria, Instant expiraEm) {}
