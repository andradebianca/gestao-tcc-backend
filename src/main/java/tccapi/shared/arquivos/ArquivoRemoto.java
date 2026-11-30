package tccapi.shared.arquivos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Metadados que a API de arquivos devolve (só o que usamos). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ArquivoRemoto(String id, String nomeOriginal, String contentType, String sha256, Long tccId) {}
