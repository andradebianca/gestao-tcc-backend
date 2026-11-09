package tccapi.tcc;

import java.time.LocalDateTime;
import java.util.List;
import tccapi.solicitacao.AlunoResumoResponse;
import tccapi.tarefa.StatusTarefa;
import tccapi.tarefa.Tarefa;

/** TccResponse + resumo das tarefas e alunos ativos (com foto), usado na lista de orientandos. */
public record TccResumoResponse(
        Long id,
        String titulo,
        String descricao,
        String areaPesquisa,
        EtapaTcc etapa,
        StatusTcc status,
        ModalidadeTcc modalidade,
        boolean aceitaIngresso,
        LocalDateTime dataInicio,
        LocalDateTime dataFim,
        Long criadorId,
        Long orientadorId,
        Long tccAnteriorId,
        long totalTarefas,
        long tarefasConcluidas,
        long aguardandoAvaliacao,
        long atrasadas,
        List<AlunoResumoResponse> alunos) {

    /** @param tarefas tarefas não removidas do TCC. */
    public static TccResumoResponse from(Tcc t, List<Tarefa> tarefas) {
        TccResponse b = TccResponse.from(t);
        return new TccResumoResponse(
                b.id(),
                b.titulo(),
                b.descricao(),
                b.areaPesquisa(),
                b.etapa(),
                b.status(),
                b.modalidade(),
                b.aceitaIngresso(),
                b.dataInicio(),
                b.dataFim(),
                b.criadorId(),
                b.orientadorId(),
                b.tccAnteriorId(),
                tarefas.size(),
                tarefas.stream().filter(x -> x.getStatus() == StatusTarefa.CONCLUIDA).count(),
                tarefas.stream().filter(x -> x.getStatus() == StatusTarefa.ENTREGUE).count(),
                tarefas.stream().filter(Tarefa::estaAtrasada).count(),
                t.participantesAtivos().stream()
                        .map(p -> AlunoResumoResponse.from(p.getAluno()))
                        .toList());
    }
}
