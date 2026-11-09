package tccapi.solicitacao;

public class MotivoObrigatorioException extends RuntimeException {
    public MotivoObrigatorioException() {
        super("Informe o motivo da recusa.");
    }
}
