package tccapi.tarefa;

import java.time.LocalDateTime;
import java.util.List;

public record TarefaResponse(
        Long id,
        Long tccId,
        Long autorId,
        String autorNome,
        String titulo,
        String descricao,
        LocalDateTime prazoInicial,
        LocalDateTime prazoEntrega,
        StatusTarefa status,
        boolean atrasada,
        boolean exigirArquivo,
        List<String> arquivoIds,
        LocalDateTime dataEvento) {

    public static TarefaResponse from(Tarefa t) {
        return new TarefaResponse(
                t.getId(),
                t.getTcc().getId(),
                t.getAutor().getId(),
                t.getAutor().getNome(),
                t.getTitulo(),
                t.getDescricao(),
                t.getPrazoInicial(),
                t.getPrazoEntrega(),
                t.getStatus(),
                t.estaAtrasada(),
                t.isExigirArquivo(),
                List.copyOf(t.getArquivoIds()),
                t.getDataEvento());
    }
}
