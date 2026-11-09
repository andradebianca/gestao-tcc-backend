package tccapi.tcc;

/** criadorNome traz o nome do líder atual; o nome do campo foi mantido por causa do front. */
public record TccVagaResponse(Long id, String titulo, String areaPesquisa, String criadorNome, EtapaTcc etapa) {
    public static TccVagaResponse from(Tcc t) {
        // sem integrante ativo não há líder; sobra o nome de quem criou
        var responsavel = t.lider() != null ? t.lider() : t.getCriador();
        return new TccVagaResponse(
                t.getId(), t.getTitulo(), t.getAreaPesquisa(), responsavel.getNome(), t.getEtapa());
    }
}
