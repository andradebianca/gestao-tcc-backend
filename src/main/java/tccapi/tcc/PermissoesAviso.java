package tccapi.tcc;

import java.util.List;

/** As permissões ou a liderança de um integrante mudaram; sai só depois que a transação é confirmada. */
public record PermissoesAviso(Long destinatarioId, Dados dados) {

    public record Dados(Long tccId, String tccTitulo, Long liderId, List<PermissaoTcc> permissoes) {}

    static PermissoesAviso de(Tcc tcc, Long alunoId) {
        return new PermissoesAviso(
                alunoId,
                new Dados(
                        tcc.getId(),
                        tcc.getTitulo(),
                        tcc.lider().getId(),
                        List.copyOf(tcc.permissoesDe(alunoId))));
    }
}
