package tccapi.tcc;

import java.util.List;
import tccapi.solicitacao.AlunoResumoResponse;

/** Integrante ativo e o que ele pode fazer agora. */
public record ParticipanteResponse(Long id, String nome, String curso, String img, List<PermissaoTcc> permissoes) {

    public static ParticipanteResponse from(Tcc tcc, TccAluno vinculo) {
        AlunoResumoResponse aluno = AlunoResumoResponse.from(vinculo.getAluno());
        return new ParticipanteResponse(
                aluno.id(),
                aluno.nome(),
                aluno.curso(),
                aluno.img(),
                List.copyOf(tcc.permissoesDe(aluno.id())));
    }
}
