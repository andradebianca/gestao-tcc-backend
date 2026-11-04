package tccapi.orientador;

/** Que situação de aluno o orientador aceita orientar. */
public enum PerfilAceitacao {
    COM_IDEIA,
    SEM_IDEIA,
    AMBOS;

    public boolean aceita(boolean alunoSemIdeia) {
        return this == AMBOS || this == (alunoSemIdeia ? SEM_IDEIA : COM_IDEIA);
    }
}
