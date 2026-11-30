package tccapi.termo;

public class MuitasTentativasException extends RuntimeException {
    public MuitasTentativasException() {
        super("Muitas senhas erradas. Aguarde " + TentativaSenha.BLOQUEIO.toMinutes() + " minutos para tentar.");
    }
}
