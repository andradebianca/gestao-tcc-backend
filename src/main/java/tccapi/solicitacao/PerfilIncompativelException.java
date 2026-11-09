package tccapi.solicitacao;

import tccapi.shared.exception.RegraNegocioException;

public class PerfilIncompativelException extends RegraNegocioException {
    public PerfilIncompativelException(boolean alunoSemIdeia) {
        super(
                alunoSemIdeia
                        ? "Este orientador só aceita alunos que já têm uma ideia de TCC."
                        : "Este orientador só aceita alunos que ainda não têm uma ideia de TCC.");
    }
}
