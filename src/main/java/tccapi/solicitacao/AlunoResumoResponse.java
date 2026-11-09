package tccapi.solicitacao;

import tccapi.aluno.Aluno;

public record AlunoResumoResponse(Long id, String nome, String curso, String img) {
    public static AlunoResumoResponse from(Aluno a) {
        return new AlunoResumoResponse(a.getId(), a.getNome(), a.getCurso() == null ? null : a.getCurso().getNome(), a.getImg());
    }
}
