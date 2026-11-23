package tccapi.timeline;

public record AlteracaoResponse(EntidadeAlterada entidade, Long entidadeId, AcaoAlteracao acao, String descricao) {

    public static AlteracaoResponse from(Alteracao a) {
        return new AlteracaoResponse(a.getEntidade(), a.getEntidadeId(), a.getAcao(), a.getDescricao());
    }
}
