package tccapi.shared.arquivos;

/** A API de arquivos não respondeu ou recusou a nossa chave: não é erro de quem está usando o sistema. */
public class ArquivosIndisponivelException extends RuntimeException {
    public ArquivosIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
